package com.tntask.modules.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client AI duy nhất mà các module gọi (SRS FR-AI-06, FR-AI-08, FR-AI-09): Google Gemini REST API,
 * lỗi/quá tải thì chuyển sang {@link GroqAiClient} nếu có GROQ_API_KEY.
 * Sử dụng Spring RestClient tích hợp sẵn, không cần SDK ngoài.
 *
 * <p>Những gì đã đo được ở gói free (11/2026) và cách xử lý:
 * <ul>
 *   <li>Lúc quá tải Gemini thường không trả 503 mà giữ request rất lâu (đo được 120 s cho một câu ngắn)
 *       và chỉ gửi header khi xong. Read timeout khi đó bị Spring bọc thành {@code RestClientException}
 *       "Error while extracting response ... application/octet-stream" (nguyên nhân SocketTimeoutException),
 *       nên mọi IOException trong chuỗi nguyên nhân đều tính là lỗi tạm thời.</li>
 *   <li>Hạn mức free rất thấp (gemini-3.5-flash: 20 request/ngày). 429 kèm "retry in ..." thì model đó bị
 *       tạm bỏ (cooldown) tới hết thời gian chờ, không gọi lại ở các lần sau.</li>
 *   <li>Phần suy nghĩ (thinking) tính vào maxOutputTokens và làm chậm: đặt thinkingLevel (mặc định low).</li>
 *   <li>Key gửi qua header {@code x-goog-api-key}, không nằm trong URL (URL lọt vào message của exception → log).</li>
 * </ul>
 */
@Slf4j
@Component
public class GeminiAiClient {

    private static final String GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models";

    @Value("${integration.ai.gemini.api-key:}")
    private String apiKey;

    @Value("${integration.ai.gemini.model:gemini-3.5-flash-lite}")
    private String model;

    @Value("${integration.ai.gemini.fallback-model:gemini-3.5-flash}")
    private String fallbackModel;

    /** {@code thinkingConfig.thinkingLevel} (Gemini 3.x); để trống = không gửi (dùng cho model 2.x). */
    @Value("${integration.ai.gemini.thinking-level:low}")
    private String thinkingLevel;

    /**
     * Tổng dung lượng âm thanh (byte gốc) tối đa gửi inline trong một request.
     * Tài liệu Gemini (audio understanding, 11/2026): cả request inline tối đa 20 MB, gồm prompt và mọi file;
     * base64 làm phình 4/3 nên giữ dữ liệu gốc dưới 14 MB (≈ 18,7 MB sau mã hoá).
     */
    public static final long MAX_INLINE_AUDIO_BYTES = 14L * 1024 * 1024;

    /** Read timeout từng lần gọi. Text ngắn để nhanh chuyển model/nhà cung cấp khi Gemini giữ request. */
    static final int GEMINI_TEXT_TIMEOUT_MS = 12_000;
    static final int AUDIO_TIMEOUT_MS = 90_000;

    /**
     * Tổng thời gian cho một lần {@link #generate}: frontend chờ trích xuất chat 60 s, nên phải trả lời
     * (kể cả null → bộ luật) trước đó. Audio chạy nền, giữ dưới watchdog 10 phút.
     */
    static final long TEXT_BUDGET_MS = 50_000;
    static final long AUDIO_BUDGET_MS = 8 * 60_000;

    private static final int TEXT_ROUNDS = 3;
    private static final int AUDIO_ROUNDS = 2;
    /** Thời gian chờ trước vòng 2, vòng 3. */
    private static final long[] RETRY_BACKOFF_MS = {2_000, 5_000};
    /** 429 không nói chờ bao lâu thì tạm bỏ model trong 60 s; tối đa 24 h. */
    private static final long DEFAULT_COOLDOWN_MS = 60_000;
    private static final long MAX_COOLDOWN_MS = 24 * 3_600_000L;

    private static final Pattern RETRY_IN = Pattern.compile(
            "retry in (?:(\\d+)h)?(?:(\\d+)m(?!s))?(?:([\\d.]+)s)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern RETRY_DELAY = Pattern.compile("\"retryDelay\"\\s*:\\s*\"([\\d.]+)s\"");

    private final RestClient restClient;
    /** Client riêng cho audio: đọc lâu hơn (90 s) vì Gemini phải nghe hết file. */
    private final RestClient audioRestClient;
    private final ObjectMapper objectMapper;
    private final GroqAiClient groqAiClient;

    /** "provider:model" → thời điểm (ms) được gọi lại, sau một 429. */
    private final Map<String, Long> cooldownUntil = new ConcurrentHashMap<>();
    /** Thay được trong test. */
    LongSupplier clock = System::currentTimeMillis;
    Sleeper sleeper = Thread::sleep;

    /** Một file ghi âm gửi cho AI; {@code label} là dòng văn bản đứng trước file (người nói, mốc giờ). */
    public record AudioInput(String label, String mimeType, byte[] data) {
    }

    @FunctionalInterface
    interface ProviderCall {
        String call() throws Exception;
    }

    @FunctionalInterface
    interface Sleeper {
        void sleep(long ms) throws InterruptedException;
    }

    /** Một lựa chọn trong chuỗi dự phòng; {@code provider} dùng để bỏ cả nhóm khi lỗi cứng (key sai...). */
    record Attempt(String provider, String model, long timeoutMs, ProviderCall call) {
        String key() {
            return provider + ":" + model;
        }
    }

    public GeminiAiClient(ObjectMapper objectMapper, GroqAiClient groqAiClient) {
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory(GEMINI_TEXT_TIMEOUT_MS))
                .build();
        this.audioRestClient = RestClient.builder()
                .requestFactory(requestFactory(AUDIO_TIMEOUT_MS))
                .build();
        this.objectMapper = objectMapper;
        this.groqAiClient = groqAiClient;
    }

    static SimpleClientHttpRequestFactory requestFactory(int readTimeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(readTimeoutMs);
        return requestFactory;
    }

    private boolean isGeminiConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** Có ít nhất một nhà cung cấp AI (GEMINI_API_KEY hoặc GROQ_API_KEY); job ghi âm dùng để báo lỗi rõ ràng. */
    public boolean isConfigured() {
        return isGeminiConfigured() || groqAiClient.isConfigured();
    }

    /**
     * Gửi prompt và nhận phản hồi văn bản (Gemini, lỗi thì Groq).
     * Trả về null nếu chưa cấu hình nhà cung cấp nào, tất cả đều lỗi hoặc hết {@link #TEXT_BUDGET_MS}.
     */
    public String generate(String prompt) {
        if (!isConfigured()) {
            log.warn("[GeminiAiClient] Chưa cấu hình GEMINI_API_KEY/GROQ_API_KEY. Fallback về chế độ quy tắc.");
            return null;
        }
        List<Attempt> attempts = new ArrayList<>();
        if (isGeminiConfigured()) {
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", generationConfig(0.2, 8192));
            for (String m : geminiModels()) {
                attempts.add(new Attempt("gemini", m, GEMINI_TEXT_TIMEOUT_MS, () -> callModel(restClient, m, body)));
            }
        }
        if (groqAiClient.isConfigured()) {
            attempts.add(new Attempt("groq", groqAiClient.modelName(), GroqAiClient.TEXT_TIMEOUT_MS,
                    () -> groqAiClient.generate(prompt)));
        }
        return callWithFallback(attempts, TEXT_ROUNDS, TEXT_BUDGET_MS);
    }

    /**
     * Gửi nhiều file ghi âm trong một request (mỗi file có một phần text mô tả đứng trước) cùng prompt,
     * nhận về văn bản (JSON) của Gemini; Gemini lỗi thì chép từng file bằng Groq Whisper (cùng dạng JSON).
     * Trả null khi chưa có API key hoặc gọi lỗi.
     *
     * @throws IllegalArgumentException khi tổng dung lượng vượt {@link #MAX_INLINE_AUDIO_BYTES} (không cắt file)
     */
    public String transcribeAudio(List<AudioInput> inputs, String prompt) {
        long total = inputs.stream().mapToLong(a -> a.data().length).sum();
        if (total > MAX_INLINE_AUDIO_BYTES) {
            throw new IllegalArgumentException("Tổng dung lượng ghi âm " + (total / (1024 * 1024))
                    + " MB vượt giới hạn " + (MAX_INLINE_AUDIO_BYTES / (1024 * 1024)) + " MB gửi được cho AI");
        }
        if (!isConfigured()) {
            log.warn("[GeminiAiClient] Chưa cấu hình GEMINI_API_KEY/GROQ_API_KEY, không chép được ghi âm.");
            return null;
        }
        List<Attempt> attempts = new ArrayList<>();
        if (isGeminiConfigured()) {
            List<Map<String, Object>> parts = new ArrayList<>();
            parts.add(Map.of("text", prompt));
            for (AudioInput input : inputs) {
                parts.add(Map.of("text", input.label()));
                parts.add(Map.of("inline_data", Map.of(
                        "mime_type", input.mimeType(),
                        "data", Base64.getEncoder().encodeToString(input.data()))));
            }
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of("parts", parts)),
                    "generationConfig", generationConfig(0.0, 16384));
            for (String m : geminiModels()) {
                attempts.add(new Attempt("gemini", m, AUDIO_TIMEOUT_MS, () -> callModel(audioRestClient, m, body)));
            }
        }
        if (groqAiClient.isConfigured()) {
            attempts.add(new Attempt("groq", groqAiClient.audioModelName(),
                    (long) GroqAiClient.AUDIO_TIMEOUT_MS * inputs.size(),
                    () -> groqAiClient.transcribeAudio(inputs)));
        }
        return callWithFallback(attempts, AUDIO_ROUNDS, AUDIO_BUDGET_MS);
    }

    private Map<String, Object> generationConfig(double temperature, int maxOutputTokens) {
        Map<String, Object> config = new HashMap<>();
        config.put("temperature", temperature);
        config.put("maxOutputTokens", maxOutputTokens);
        config.put("responseMimeType", "application/json");
        if (thinkingLevel != null && !thinkingLevel.isBlank()) {
            config.put("thinkingConfig", Map.of("thinkingLevel", thinkingLevel.trim()));
        }
        return config;
    }

    /**
     * Chạy lần lượt các lựa chọn, tối đa {@code rounds} vòng, trong {@code budgetMs}:
     * <ul>
     *   <li>lỗi tạm thời (5xx, timeout/IO, phản hồi rỗng): sang lựa chọn kế, vòng sau thử lại;</li>
     *   <li>429: tạm bỏ model đó tới hết thời gian chờ Gemini/Groq báo (cả các lần gọi sau);</li>
     *   <li>kết quả cố định (bị chặn, cắt vì MAX_TOKENS): bỏ model đó trong lần gọi này;</li>
     *   <li>lỗi cứng khác (400, 401, 403, 404): bỏ cả nhà cung cấp trong lần gọi này.</li>
     * </ul>
     * Lựa chọn nào có timeout vượt thời gian còn lại thì bỏ qua, để không trả lời trễ hơn budget.
     */
    String callWithFallback(List<Attempt> attempts, int rounds, long budgetMs) {
        long deadline = clock.getAsLong() + budgetMs;
        List<Attempt> alive = new ArrayList<>(attempts);
        int roundsRun = 0;
        for (int round = 0; round < rounds && !alive.isEmpty(); round++) {
            if (round > 0) {
                long waitMs = RETRY_BACKOFF_MS[Math.min(round - 1, RETRY_BACKOFF_MS.length - 1)];
                if (clock.getAsLong() + waitMs >= deadline) {
                    break;
                }
                log.warn("[GeminiAiClient] AI đang quá tải, chờ {} ms rồi thử lại (vòng {}/{})", waitMs, round + 1, rounds);
                try {
                    sleeper.sleep(waitMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
            roundsRun++;
            for (Attempt attempt : new ArrayList<>(alive)) {
                if (!alive.contains(attempt)) {
                    continue; // bị bỏ cùng nhóm nhà cung cấp ở lần thử trước trong vòng này
                }
                long now = clock.getAsLong();
                Long until = cooldownUntil.get(attempt.key());
                if (until != null && until > now) {
                    log.info("[GeminiAiClient] Bỏ qua {} (hết hạn mức, thử lại sau {} s)", attempt.key(), (until - now) / 1000);
                    alive.remove(attempt);
                    continue;
                }
                if (now + attempt.timeoutMs() > deadline) {
                    log.warn("[GeminiAiClient] Bỏ qua {}: không đủ thời gian còn lại", attempt.key());
                    continue;
                }
                try {
                    String result = attempt.call().call();
                    if (round > 0 || attempt != attempts.get(0)) {
                        log.info("[GeminiAiClient] Trả lời bởi {} (vòng {})", attempt.key(), round + 1);
                    }
                    return result;
                } catch (Exception e) {
                    String reason = describe(e);
                    switch (classify(e)) {
                        case TRANSIENT -> log.warn("[GeminiAiClient] {} lỗi tạm thời: {}", attempt.key(), reason);
                        case RATE_LIMITED -> {
                            long cooldown = retryAfterMs(e);
                            cooldownUntil.put(attempt.key(), clock.getAsLong() + cooldown);
                            alive.remove(attempt);
                            log.warn("[GeminiAiClient] {} hết hạn mức (429), tạm bỏ {} s", attempt.key(), cooldown / 1000);
                        }
                        case DETERMINISTIC -> {
                            alive.remove(attempt);
                            log.warn("[GeminiAiClient] {}: {}, chuyển lựa chọn khác", attempt.key(), reason);
                        }
                        case FATAL -> {
                            alive.removeIf(a -> a.provider().equals(attempt.provider()));
                            log.error("[GeminiAiClient] {} lỗi không thử lại được, bỏ {}: {}",
                                    attempt.key(), attempt.provider(), reason);
                        }
                        default -> {
                            alive.remove(attempt);
                            log.warn("[GeminiAiClient] {}: {}, chuyển lựa chọn khác", attempt.key(), reason);
                        }
                    }
                }
            }
        }
        log.error("[GeminiAiClient] Không nhà cung cấp AI nào trả lời được ({} vòng đã chạy), trả null để caller fallback",
                roundsRun);
        return null;
    }

    private List<String> geminiModels() {
        if (fallbackModel == null || fallbackModel.isBlank() || fallbackModel.equals(model)) {
            return List.of(model);
        }
        return List.of(model, fallbackModel);
    }

    String callModel(RestClient client, String modelName, Map<String, Object> requestBody) throws Exception {
        String responseStr = client.post()
                .uri(GEMINI_API_BASE + "/" + modelName + ":generateContent")
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);
        return extractText(objectMapper.readTree(responseStr), modelName);
    }

    /**
     * Ghép mọi phần text (bỏ phần "thought").
     * Bị chặn / cắt vì hết token → {@link DeterministicResponseException} (thử lại cùng model vô ích);
     * không có text vì lý do khác → {@link EmptyResponseException} (lỗi tạm thời).
     */
    static String extractText(JsonNode root, String modelName) {
        String blockReason = root.path("promptFeedback").path("blockReason").asText("");
        JsonNode candidate = root.path("candidates").path(0);
        String finishReason = candidate.path("finishReason").asText("");
        if (!blockReason.isEmpty()) {
            throw new DeterministicResponseException("Gemini (" + modelName + ") chặn prompt: " + blockReason);
        }
        StringBuilder text = new StringBuilder();
        for (JsonNode part : candidate.path("content").path("parts")) {
            if (!part.path("thought").asBoolean(false) && part.hasNonNull("text")) {
                text.append(part.path("text").asText());
            }
        }
        if ("MAX_TOKENS".equals(finishReason)) {
            throw new DeterministicResponseException("Gemini (" + modelName + ") bị cắt vì hết token");
        }
        if (text.toString().isBlank()) {
            if (finishReason.equals("SAFETY") || finishReason.equals("RECITATION")
                    || finishReason.equals("PROHIBITED_CONTENT") || finishReason.equals("BLOCKLIST")) {
                throw new DeterministicResponseException("Gemini (" + modelName + ") chặn phản hồi: " + finishReason);
            }
            throw new EmptyResponseException("Gemini (" + modelName + ") trả về phản hồi rỗng, finishReason="
                    + (finishReason.isEmpty() ? "?" : finishReason));
        }
        return text.toString();
    }

    /** Phản hồi 200 nhưng không có nội dung — đáng thử lại như quá tải. */
    static class EmptyResponseException extends RuntimeException {
        EmptyResponseException(String message) {
            super(message);
        }
    }

    /** Phản hồi 200 nhưng dùng không được và gọi lại cùng model cũng thế (bị chặn, cắt vì hết token). */
    static class DeterministicResponseException extends RuntimeException {
        DeterministicResponseException(String message) {
            super(message);
        }
    }

    enum ErrorKind { TRANSIENT, RATE_LIMITED, DETERMINISTIC, FATAL }

    static ErrorKind classify(Exception e) {
        if (e instanceof RestClientResponseException re) {
            int code = re.getStatusCode().value();
            if (code == 429) {
                return ErrorKind.RATE_LIMITED;
            }
            if (code >= 500 || code == 408) {
                return ErrorKind.TRANSIENT;
            }
            return ErrorKind.FATAL;
        }
        if (e instanceof DeterministicResponseException) {
            return ErrorKind.DETERMINISTIC;
        }
        if (e instanceof EmptyResponseException || e instanceof ResourceAccessException || hasIoCause(e)) {
            return ErrorKind.TRANSIENT;
        }
        return ErrorKind.FATAL;
    }

    /** Read timeout sau khi đã gửi request bị Spring bọc trong RestClientException thường, nguyên nhân là IOException. */
    private static boolean hasIoCause(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof IOException) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }

    /**
     * Thời gian chờ sau 429: header Retry-After (Groq), "Please retry in 3h28m54.3s" hoặc RetryInfo.retryDelay
     * (Gemini); không có thì {@link #DEFAULT_COOLDOWN_MS}.
     */
    static long retryAfterMs(Exception e) {
        long ms = -1;
        if (e instanceof RestClientResponseException re) {
            String header = re.getResponseHeaders() == null ? null : re.getResponseHeaders().getFirst("retry-after");
            if (header != null) {
                try {
                    ms = (long) (Double.parseDouble(header.trim()) * 1000);
                } catch (NumberFormatException ignored) {
                    // dạng ngày HTTP: bỏ qua, dùng các cách sau
                }
            }
            String body = re.getResponseBodyAsString();
            if (ms < 0) {
                Matcher m = RETRY_IN.matcher(body);
                while (m.find()) {
                    if (m.group(1) != null || m.group(2) != null || m.group(3) != null) {
                        double sec = (m.group(1) == null ? 0 : Long.parseLong(m.group(1)) * 3600)
                                + (m.group(2) == null ? 0 : Long.parseLong(m.group(2)) * 60)
                                + (m.group(3) == null ? 0 : Double.parseDouble(m.group(3)));
                        ms = (long) (sec * 1000);
                        break;
                    }
                }
            }
            if (ms < 0) {
                Matcher m = RETRY_DELAY.matcher(body);
                if (m.find()) {
                    ms = (long) (Double.parseDouble(m.group(1)) * 1000);
                }
            }
        }
        if (ms <= 0) {
            ms = DEFAULT_COOLDOWN_MS;
        }
        return Math.min(ms, MAX_COOLDOWN_MS);
    }

    /** Mô tả lỗi ngắn gọn cho log (body 429 của Gemini dài cả nghìn ký tự). */
    private static String describe(Exception e) {
        String msg = e instanceof RestClientResponseException re
                ? re.getStatusCode().value() + " " + re.getStatusText()
                : e.getClass().getSimpleName() + ": " + e.getMessage();
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        if (root != e) {
            msg += " (" + root.getClass().getSimpleName() + ": " + root.getMessage() + ")";
        }
        return msg.length() > 300 ? msg.substring(0, 300) + "..." : msg;
    }
}

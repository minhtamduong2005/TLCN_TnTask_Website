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

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Client giao tiếp với Google Gemini REST API (SRS FR-AI-06, FR-AI-08, FR-AI-09).
 * Sử dụng Spring RestClient tích hợp sẵn (Spring 6.1+, Spring Boot 3.2+).
 * Không cần SDK ngoài, payload tuân theo Gemini generateContent API.
 */
@Slf4j
@Component
public class GeminiAiClient {

    private static final String GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models";

    @Value("${integration.ai.gemini.api-key:}")
    private String apiKey;

    @Value("${integration.ai.gemini.model:gemini-3.5-flash}")
    private String model;

    @Value("${integration.ai.gemini.fallback-model:gemini-3.5-flash-lite}")
    private String fallbackModel;

    /**
     * Tổng dung lượng âm thanh (byte gốc) tối đa gửi inline trong một request.
     * Tài liệu Gemini (audio understanding, 11/2026): cả request inline tối đa 20 MB, gồm prompt và mọi file;
     * base64 làm phình 4/3 nên giữ dữ liệu gốc dưới 14 MB (≈ 18,7 MB sau mã hoá).
     */
    public static final long MAX_INLINE_AUDIO_BYTES = 14L * 1024 * 1024;

    /** Số vòng thử (chính → dự phòng) khi Gemini quá tải; audio ít hơn vì mỗi lần gọi có thể tới 90 s (watchdog 10 phút). */
    private static final int TEXT_ROUNDS = 3;
    private static final int AUDIO_ROUNDS = 2;
    /** Thời gian chờ trước vòng 2, vòng 3. */
    private static final long[] RETRY_BACKOFF_MS = {2_000, 5_000};

    private final RestClient restClient;
    /** Client riêng cho audio: đọc lâu hơn (90 s) vì Gemini phải nghe hết file. */
    private final RestClient audioRestClient;
    private final ObjectMapper objectMapper;

    /** Một file ghi âm gửi cho Gemini; {@code label} là dòng văn bản đứng trước file (người nói, mốc giờ). */
    public record AudioInput(String label, String mimeType, byte[] data) {
    }

    public GeminiAiClient(ObjectMapper objectMapper) {
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory(20_000))
                .build();
        this.audioRestClient = RestClient.builder()
                .requestFactory(requestFactory(90_000))
                .build();
        this.objectMapper = objectMapper;
    }

    private static SimpleClientHttpRequestFactory requestFactory(int readTimeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(readTimeoutMs);
        return requestFactory;
    }

    /** Đã cấu hình GEMINI_API_KEY chưa (job ghi âm dùng để báo lỗi rõ ràng). */
    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Gửi prompt và nhận phản hồi văn bản từ Gemini.
     * Trả về null nếu API key chưa được cấu hình hoặc có lỗi.
     */
    public String generate(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("[GeminiAiClient] GEMINI_API_KEY chưa được cấu hình. Fallback về chế độ quy tắc.");
            return null;
        }

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(
                                Map.of("text", prompt)
                        ))
                ),
                "generationConfig", Map.of(
                        "temperature", 0.2,
                        "maxOutputTokens", 8192,
                        "responseMimeType", "application/json"
                )
        );

        return callWithFallback(restClient, requestBody, TEXT_ROUNDS);
    }

    /**
     * Gửi nhiều file ghi âm trong một request (mỗi file có một phần text mô tả đứng trước) cùng prompt,
     * nhận về văn bản (JSON) của Gemini. Trả null khi chưa có API key hoặc gọi lỗi.
     *
     * @throws IllegalArgumentException khi tổng dung lượng vượt {@link #MAX_INLINE_AUDIO_BYTES} (không cắt file)
     */
    public String transcribeAudio(List<AudioInput> inputs, String prompt) {
        long total = inputs.stream().mapToLong(a -> a.data().length).sum();
        if (total > MAX_INLINE_AUDIO_BYTES) {
            throw new IllegalArgumentException("Tổng dung lượng ghi âm " + (total / (1024 * 1024))
                    + " MB vượt giới hạn " + (MAX_INLINE_AUDIO_BYTES / (1024 * 1024)) + " MB gửi được cho Gemini");
        }
        if (!isConfigured()) {
            log.warn("[GeminiAiClient] GEMINI_API_KEY chưa được cấu hình, không chép được ghi âm.");
            return null;
        }

        List<Map<String, Object>> parts = new ArrayList<>();
        parts.add(Map.of("text", prompt));
        for (AudioInput input : inputs) {
            parts.add(Map.of("text", input.label()));
            parts.add(Map.of("inline_data", Map.of(
                    "mime_type", input.mimeType(),
                    "data", Base64.getEncoder().encodeToString(input.data()))));
        }
        Map<String, Object> requestBody = Map.of(
                "contents", List.of(Map.of("parts", parts)),
                "generationConfig", Map.of(
                        "temperature", 0.0,
                        "maxOutputTokens", 16384,
                        "responseMimeType", "application/json"
                )
        );
        return callWithFallback(audioRestClient, requestBody, AUDIO_ROUNDS);
    }

    /**
     * Gọi model chính, quá tải thì model dự phòng; cả hai đều quá tải thì chờ rồi thử lại cả vòng.
     * 503 "high demand" của Gemini thường chỉ kéo dài vài giây, nên một lần lỗi không đủ để rơi về bộ luật.
     * Lỗi không phải quá tải (400, key sai...) thì dừng ngay.
     */
    private String callWithFallback(RestClient client, Map<String, Object> requestBody, int rounds) {
        for (int round = 0; round < rounds; round++) {
            if (round > 0) {
                long waitMs = RETRY_BACKOFF_MS[Math.min(round - 1, RETRY_BACKOFF_MS.length - 1)];
                log.warn("[GeminiAiClient] Gemini đang quá tải, chờ {} ms rồi thử lại (vòng {}/{})", waitMs, round + 1, rounds);
                try {
                    Thread.sleep(waitMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
            try {
                return callModel(client, model, requestBody);
            } catch (Exception e) {
                log.error("[GeminiAiClient] Lỗi khi gọi Gemini API (model {}): {}", model, e.getMessage());
                if (!isOverloaded(e)) {
                    return null;
                }
            }
            if (fallbackModel == null || fallbackModel.isBlank() || fallbackModel.equals(model)) {
                continue;
            }
            // Model chính quá tải (429/5xx/timeout/phản hồi rỗng): thử model dự phòng.
            log.warn("[GeminiAiClient] Model {} quá tải, thử model dự phòng {}", model, fallbackModel);
            try {
                return callModel(client, fallbackModel, requestBody);
            } catch (Exception e2) {
                log.error("[GeminiAiClient] Model dự phòng {} cũng lỗi: {}", fallbackModel, e2.getMessage());
                if (!isOverloaded(e2)) {
                    return null;
                }
            }
        }
        log.error("[GeminiAiClient] Gemini vẫn quá tải sau {} vòng thử, trả null để caller fallback", rounds);
        return null;
    }

    private String callModel(RestClient client, String modelName, Map<String, Object> requestBody) throws Exception {
        String url = GEMINI_API_BASE + "/" + modelName + ":generateContent?key=" + apiKey;
        String responseStr = client.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);

        // Ghép mọi phần text (bỏ phần "thought"); không có text thì coi như lỗi tạm thời để thử model/vòng khác,
        // thay vì NullPointerException làm rơi thẳng về bộ luật.
        JsonNode candidate = objectMapper.readTree(responseStr).path("candidates").path(0);
        StringBuilder text = new StringBuilder();
        for (JsonNode part : candidate.path("content").path("parts")) {
            if (!part.path("thought").asBoolean(false) && part.hasNonNull("text")) {
                text.append(part.path("text").asText());
            }
        }
        if (text.toString().isBlank()) {
            throw new EmptyResponseException("Gemini (" + modelName + ") trả về phản hồi rỗng, finishReason="
                    + candidate.path("finishReason").asText("?"));
        }
        return text.toString();
    }

    /** Phản hồi 200 nhưng không có nội dung (bị chặn, hết token...) — đáng thử lại như quá tải. */
    static class EmptyResponseException extends RuntimeException {
        EmptyResponseException(String message) {
            super(message);
        }
    }

    /** 429 (hết quota), 5xx (503 high demand), lỗi mạng/timeout hoặc phản hồi rỗng — đáng thử model khác. */
    private static boolean isOverloaded(Exception e) {
        if (e instanceof RestClientResponseException re) {
            int code = re.getStatusCode().value();
            return code == 429 || code >= 500;
        }
        return e instanceof ResourceAccessException || e instanceof EmptyResponseException;
    }
}

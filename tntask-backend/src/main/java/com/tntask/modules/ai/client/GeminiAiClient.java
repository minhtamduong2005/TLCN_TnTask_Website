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

        return callWithFallback(restClient, requestBody);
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
        return callWithFallback(audioRestClient, requestBody);
    }

    private String callWithFallback(RestClient client, Map<String, Object> requestBody) {
        try {
            return callModel(client, model, requestBody);
        } catch (Exception e) {
            log.error("[GeminiAiClient] Lỗi khi gọi Gemini API (model {}): {}", model, e.getMessage());
            if (!isOverloaded(e) || fallbackModel == null || fallbackModel.isBlank()
                    || fallbackModel.equals(model)) {
                return null;
            }
            // Model chính quá tải (429/5xx): thử model dự phòng một lần.
            log.warn("[GeminiAiClient] Model {} quá tải, thử model dự phòng {}", model, fallbackModel);
            try {
                return callModel(client, fallbackModel, requestBody);
            } catch (Exception e2) {
                log.error("[GeminiAiClient] Model dự phòng {} cũng lỗi: {}", fallbackModel, e2.getMessage());
                return null;
            }
        }
    }

    private String callModel(RestClient client, String modelName, Map<String, Object> requestBody) throws Exception {
        String url = GEMINI_API_BASE + "/" + modelName + ":generateContent?key=" + apiKey;
        String responseStr = client.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);

        JsonNode root = objectMapper.readTree(responseStr);
        return root.path("candidates").get(0)
                .path("content").path("parts").get(0)
                .path("text").asText();
    }

    /** 429 (hết quota), 5xx (503 high demand), hoặc lỗi mạng/timeout — đáng thử model khác. */
    private static boolean isOverloaded(Exception e) {
        if (e instanceof RestClientResponseException re) {
            int code = re.getStatusCode().value();
            return code == 429 || code >= 500;
        }
        return e instanceof ResourceAccessException;
    }
}

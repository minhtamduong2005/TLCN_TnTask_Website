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

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public GeminiAiClient(ObjectMapper objectMapper) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(20_000);
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
        this.objectMapper = objectMapper;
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

        try {
            return callModel(model, requestBody);
        } catch (Exception e) {
            log.error("[GeminiAiClient] Lỗi khi gọi Gemini API (model {}): {}", model, e.getMessage());
            if (!isOverloaded(e) || fallbackModel == null || fallbackModel.isBlank()
                    || fallbackModel.equals(model)) {
                return null;
            }
            // Model chính quá tải (429/5xx): thử model dự phòng một lần.
            log.warn("[GeminiAiClient] Model {} quá tải, thử model dự phòng {}", model, fallbackModel);
            try {
                return callModel(fallbackModel, requestBody);
            } catch (Exception e2) {
                log.error("[GeminiAiClient] Model dự phòng {} cũng lỗi: {}", fallbackModel, e2.getMessage());
                return null;
            }
        }
    }

    private String callModel(String modelName, Map<String, Object> requestBody) throws Exception {
        String url = GEMINI_API_BASE + "/" + modelName + ":generateContent?key=" + apiKey;
        String responseStr = restClient.post()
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

package com.tntask.modules.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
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

    @Value("${integration.ai.gemini.model:gemini-1.5-flash}")
    private String model;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public GeminiAiClient(ObjectMapper objectMapper) {
        this.restClient = RestClient.builder().build();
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

        String trimmedKey = apiKey.trim();
        if (!trimmedKey.startsWith("AIzaSy")) {
            log.warn("[GeminiAiClient] CẢNH BÁO: GEMINI_API_KEY hiện tại (bắt đầu bằng '{}') có thể không hợp lệ. " +
                     "Khóa Google AI Studio API thường bắt đầu bằng 'AIzaSy...'. " +
                     "Lấy key miễn phí tại: https://aistudio.google.com/app/apikey", 
                     trimmedKey.substring(0, Math.min(8, trimmedKey.length())));
        }

        String effectiveModel = (model != null && !model.isBlank())
                ? model.trim().toLowerCase().replaceAll("\\s+", "-")
                : "gemini-1.5-flash";

        String url = GEMINI_API_BASE + "/" + effectiveModel + ":generateContent?key=" + trimmedKey;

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

        } catch (RestClientResponseException e) {
            log.error("[GeminiAiClient] Lỗi HTTP {} từ Google Gemini API (model={}): {}",
                    e.getStatusCode(), effectiveModel, e.getResponseBodyAsString());
            return null;
        } catch (Exception e) {
            log.error("[GeminiAiClient] Lỗi khi gọi Gemini API (model={}): {}", effectiveModel, e.getMessage());
            return null;
        }
    }
}

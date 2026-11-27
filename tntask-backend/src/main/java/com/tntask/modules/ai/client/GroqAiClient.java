package com.tntask.modules.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Nhà cung cấp AI dự phòng: Groq (API chuẩn OpenAI, gói free). Chỉ được {@link GeminiAiClient} gọi
 * khi Gemini lỗi/quá tải, để một đợt 503 của Google không đẩy cả hệ thống về bộ luật từ khoá.
 * Text: {@code /chat/completions}; ghi âm: Whisper {@code /audio/transcriptions} (từng file một).
 * Không cấu hình {@code GROQ_API_KEY} thì mọi hàm trả null.
 */
@Slf4j
@Component
public class GroqAiClient {

    private static final String GROQ_API_BASE = "https://api.groq.com/openai/v1";

    /** Whisper hay "bịa" câu kết video YouTube khi gặp đoạn im lặng (micro tắt tiếng vẫn ghi silence). */
    private static final Pattern WHISPER_HALLUCINATION = Pattern.compile(
            "subscribe (cho )?kênh|đăng k[ýí] (cho )?kênh|ghiền mì gõ|theo dõi kênh"
                    + "|cảm ơn các bạn đã (theo dõi|xem|lắng nghe)|like và share|bấm chuông|amara\\.org|vietsub",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** Đoạn Whisper tự đánh giá nhiều khả năng không có tiếng nói. */
    private static final double MAX_NO_SPEECH_PROB = 0.6;

    @Value("${integration.ai.groq.api-key:}")
    private String apiKey;

    @Value("${integration.ai.groq.model:openai/gpt-oss-120b}")
    private String model;

    @Value("${integration.ai.groq.audio-model:whisper-large-v3}")
    private String audioModel;

    /** Read timeout: text 20 s (Groq thường trả lời vài giây), Whisper 90 s cho mỗi file. */
    static final int TEXT_TIMEOUT_MS = 20_000;
    static final int AUDIO_TIMEOUT_MS = 90_000;

    private final RestClient restClient;
    private final RestClient audioRestClient;
    private final ObjectMapper objectMapper;

    public GroqAiClient(ObjectMapper objectMapper) {
        this.restClient = RestClient.builder()
                .requestFactory(GeminiAiClient.requestFactory(TEXT_TIMEOUT_MS)).build();
        this.audioRestClient = RestClient.builder()
                .requestFactory(GeminiAiClient.requestFactory(AUDIO_TIMEOUT_MS)).build();
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Gửi prompt, trả văn bản trả lời (prompt đã yêu cầu JSON array nên không bật {@code response_format},
     * chế độ json_object của Groq chỉ cho phép object ở gốc).
     *
     * @throws Exception khi gọi lỗi; GeminiAiClient.classify phân loại để biết có nên thử lại
     */
    String generate(String prompt) throws Exception {
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "temperature", 0.2,
                "max_completion_tokens", 8192
        );
        String response = restClient.post()
                .uri(GROQ_API_BASE + "/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        JsonNode choice = objectMapper.readTree(response).path("choices").path(0);
        String text = choice.path("message").path("content").asText("");
        if ("length".equals(choice.path("finish_reason").asText(""))) {
            throw new GeminiAiClient.DeterministicResponseException("Groq (" + model + ") bị cắt vì hết token");
        }
        if (text.isBlank()) {
            throw new GeminiAiClient.EmptyResponseException("Groq (" + model + ") trả về phản hồi rỗng");
        }
        return text;
    }

    /**
     * Chép lời từng file bằng Whisper rồi gộp thành cùng dạng JSON mà prompt Gemini yêu cầu:
     * {@code [{"fileIndex": i, "startSec": s, "text": "..."}]} (fileIndex từ 1, startSec tính từ đầu file).
     * Whisper không biết nhãn người nói, nhưng mỗi file đã là micro của một người nên không cần.
     * Đoạn im lặng (no_speech_prob cao) và câu "bịa" quen thuộc bị bỏ; tiếng vọng giữa các file
     * do {@code MeetingRecordingProcessor} lọc như với Gemini.
     */
    String transcribeAudio(List<GeminiAiClient.AudioInput> inputs) throws Exception {
        ArrayNode result = objectMapper.createArrayNode();
        for (int i = 0; i < inputs.size(); i++) {
            GeminiAiClient.AudioInput input = inputs.get(i);
            String response = transcribeOne(input, i + 1);
            for (JsonNode seg : objectMapper.readTree(response).path("segments")) {
                String text = seg.path("text").asText("").replaceAll("\\s+", " ").trim();
                if (text.isEmpty()
                        || seg.path("no_speech_prob").asDouble(0) > MAX_NO_SPEECH_PROB
                        || WHISPER_HALLUCINATION.matcher(text).find()) {
                    continue;
                }
                result.addObject()
                        .put("fileIndex", i + 1)
                        .put("startSec", seg.path("start").asDouble(0))
                        .put("text", text);
            }
        }
        return objectMapper.writeValueAsString(result);
    }

    String transcribeOne(GeminiAiClient.AudioInput input, int fileIndex) {
        String filename = "file" + fileIndex + "." + extension(input.mimeType());
        ByteArrayResource file = new ByteArrayResource(input.data()) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", file);
        form.add("model", audioModel);
        form.add("language", "vi");
        form.add("temperature", "0");
        form.add("response_format", "verbose_json");
        return audioRestClient.post()
                .uri(GROQ_API_BASE + "/audio/transcriptions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .body(String.class);
    }

    /** Groq đoán định dạng theo đuôi tên file. */
    static String extension(String mimeType) {
        String base = mimeType == null ? "" : mimeType.toLowerCase(Locale.ROOT);
        if (base.contains("ogg")) {
            return "ogg";
        }
        if (base.contains("mp4") || base.contains("m4a")) {
            return "m4a";
        }
        return "webm";
    }

    String modelName() {
        return model;
    }

    String audioModelName() {
        return audioModel;
    }
}

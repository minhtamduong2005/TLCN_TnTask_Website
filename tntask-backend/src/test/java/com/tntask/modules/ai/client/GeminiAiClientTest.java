package com.tntask.modules.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClientException;

import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Chuỗi dự phòng Gemini lite → Gemini flash → Groq, phân loại lỗi, cooldown 429, budget thời gian. */
class GeminiAiClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicLong now = new AtomicLong(1_000_000);
    private GroqAiClient groq;
    private GeminiAiClient gemini;

    @BeforeEach
    void setUp() {
        groq = mock(GroqAiClient.class);
        when(groq.modelName()).thenReturn("groq-text");
        when(groq.audioModelName()).thenReturn("groq-audio");
        gemini = spy(new GeminiAiClient(objectMapper, groq));
        ReflectionTestUtils.setField(gemini, "apiKey", "gemini-key");
        ReflectionTestUtils.setField(gemini, "model", "lite");
        ReflectionTestUtils.setField(gemini, "fallbackModel", "flash");
        ReflectionTestUtils.setField(gemini, "thinkingLevel", "low");
        gemini.clock = now::get;
        gemini.sleeper = now::addAndGet; // chờ = đẩy đồng hồ, không ngủ thật
    }

    private static HttpServerErrorException overloaded() {
        return HttpServerErrorException.create(HttpStatus.SERVICE_UNAVAILABLE, "high demand", null, null, null);
    }

    /** Đúng lỗi trong log thật: Gemini giữ request quá read timeout, Spring bọc SocketTimeoutException. */
    private static RestClientException readTimeout() {
        return new RestClientException(
                "Error while extracting response for type [java.lang.String] and content type [application/octet-stream]",
                new SocketTimeoutException("Read timed out"));
    }

    private static HttpClientErrorException tooManyRequests(String body, HttpHeaders headers) {
        return HttpClientErrorException.create(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", headers,
                body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("Model chính trả lời được thì không gọi model dự phòng hay Groq")
    void mainOk() throws Exception {
        when(groq.isConfigured()).thenReturn(true);
        doReturn("[]").when(gemini).callModel(any(), eq("lite"), anyMap());

        assertThat(gemini.generate("p")).isEqualTo("[]");
        verify(gemini, never()).callModel(any(), eq("flash"), anyMap());
        verify(groq, never()).generate(anyString());
    }

    @Test
    @DisplayName("Read timeout (RestClientException + SocketTimeoutException) là lỗi tạm thời → thử model dự phòng")
    void readTimeout_isTransient() throws Exception {
        doThrow(readTimeout()).when(gemini).callModel(any(), eq("lite"), anyMap());
        doReturn("[1]").when(gemini).callModel(any(), eq("flash"), anyMap());

        assertThat(gemini.generate("p")).isEqualTo("[1]");
        assertThat(GeminiAiClient.classify(readTimeout())).isEqualTo(GeminiAiClient.ErrorKind.TRANSIENT);
    }

    @Test
    @DisplayName("Cả hai model Gemini 503 → Groq trả lời ngay trong vòng 1")
    void geminiOverloaded_fallsBackToGroq() throws Exception {
        when(groq.isConfigured()).thenReturn(true);
        doThrow(overloaded()).when(gemini).callModel(any(), anyString(), anyMap());
        when(groq.generate("p")).thenReturn("[{\"title\":\"x\"}]");

        assertThat(gemini.generate("p")).isEqualTo("[{\"title\":\"x\"}]");
        verify(gemini).callModel(any(), eq("lite"), anyMap());
        verify(gemini).callModel(any(), eq("flash"), anyMap());
        verify(groq, times(1)).generate("p");
    }

    @Test
    @DisplayName("Gemini 400 → bỏ cả Gemini (không thử flash), sang Groq")
    void geminiBadRequest_skipsWholeProvider() throws Exception {
        when(groq.isConfigured()).thenReturn(true);
        doThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "bad", null, null, null))
                .when(gemini).callModel(any(), eq("lite"), anyMap());
        when(groq.generate("p")).thenReturn("[]");

        assertThat(gemini.generate("p")).isEqualTo("[]");
        verify(gemini, never()).callModel(any(), eq("flash"), anyMap());
    }

    @Test
    @DisplayName("Gemini 400 và Groq 401 → trả null ngay trong vòng 1, không chờ")
    void bothFatal_returnsNullWithoutWaiting() throws Exception {
        when(groq.isConfigured()).thenReturn(true);
        doThrow(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "bad", null, null, null))
                .when(gemini).callModel(any(), eq("lite"), anyMap());
        when(groq.generate("p")).thenThrow(
                HttpClientErrorException.create(HttpStatus.UNAUTHORIZED, "key", null, null, null));
        long start = now.get();

        assertThat(gemini.generate("p")).isNull();
        assertThat(now.get()).isEqualTo(start);
        verify(groq, times(1)).generate("p");
    }

    @Test
    @DisplayName("429 hết hạn mức ngày → model bị tạm bỏ, lần gọi sau không gọi lại tới khi hết thời gian chờ")
    void rateLimited_cooldownAcrossCalls() throws Exception {
        doThrow(tooManyRequests("{\"error\":{\"message\":\"Quota exceeded ... Please retry in 3h28m54.3s.\"}}", null))
                .when(gemini).callModel(any(), eq("lite"), anyMap());
        doReturn("[]").when(gemini).callModel(any(), eq("flash"), anyMap());

        assertThat(gemini.generate("p")).isEqualTo("[]");
        assertThat(gemini.generate("p")).isEqualTo("[]");
        verify(gemini, times(1)).callModel(any(), eq("lite"), anyMap());
        verify(gemini, times(2)).callModel(any(), eq("flash"), anyMap());

        now.addAndGet((3 * 3600 + 29 * 60) * 1000L); // hết thời gian chờ
        gemini.generate("p");
        verify(gemini, times(2)).callModel(any(), eq("lite"), anyMap());
    }

    @Test
    @DisplayName("Đọc thời gian chờ sau 429: Retry-After, 'retry in', retryDelay, mặc định 60 s")
    void retryAfterParsing() {
        HttpHeaders h = new HttpHeaders();
        h.add("retry-after", "7");
        assertThat(GeminiAiClient.retryAfterMs(tooManyRequests("{}", h))).isEqualTo(7_000);
        assertThat(GeminiAiClient.retryAfterMs(tooManyRequests("Please retry in 3h28m54.5s.", null)))
                .isEqualTo((3 * 3600 + 28 * 60) * 1000L + 54_500);
        assertThat(GeminiAiClient.retryAfterMs(tooManyRequests("Please retry in 41.2s.", null))).isEqualTo(41_200);
        assertThat(GeminiAiClient.retryAfterMs(tooManyRequests("{\"retryDelay\": \"12s\"}", null))).isEqualTo(12_000);
        assertThat(GeminiAiClient.retryAfterMs(tooManyRequests("{}", null))).isEqualTo(60_000);
    }

    @Test
    @DisplayName("MAX_TOKENS ở model chính → không thử lại model đó ở các vòng sau")
    void deterministic_droppedForThisCall() throws Exception {
        doThrow(new GeminiAiClient.DeterministicResponseException("cut"))
                .when(gemini).callModel(any(), eq("lite"), anyMap());
        doThrow(overloaded()).when(gemini).callModel(any(), eq("flash"), anyMap());

        assertThat(gemini.generate("p")).isNull();
        verify(gemini, times(1)).callModel(any(), eq("lite"), anyMap());
        verify(gemini, times(3)).callModel(any(), eq("flash"), anyMap());
    }

    @Test
    @DisplayName("Không gọi lựa chọn nào có timeout vượt quá thời gian còn lại (budget 50 s)")
    void budget_skipsAttemptsThatWouldOverrun() throws Exception {
        doAnswer(inv -> {
            now.addAndGet(20_000); // mỗi lần gọi Gemini tốn 20 s rồi lỗi tạm thời
            throw readTimeout();
        }).when(gemini).callModel(any(), anyString(), anyMap());
        long start = now.get();

        assertThat(gemini.generate("p")).isNull();
        verify(gemini, times(1)).callModel(any(), eq("lite"), anyMap());
        verify(gemini, times(1)).callModel(any(), eq("flash"), anyMap());
        assertThat(now.get() - start).isLessThanOrEqualTo(GeminiAiClient.TEXT_BUDGET_MS);
    }

    @Test
    @DisplayName("Đọc phản hồi Gemini: bỏ phần thought, chặn / MAX_TOKENS là cố định, rỗng là tạm thời")
    void extractText() throws Exception {
        JsonNode ok = objectMapper.readTree("""
                {"candidates":[{"finishReason":"STOP","content":{"parts":[
                  {"text":"nghĩ...","thought":true},{"text":"[]"}]}}]}""");
        assertThat(GeminiAiClient.extractText(ok, "m")).isEqualTo("[]");

        JsonNode blocked = objectMapper.readTree("{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}");
        assertThatThrownBy(() -> GeminiAiClient.extractText(blocked, "m"))
                .isInstanceOf(GeminiAiClient.DeterministicResponseException.class);

        JsonNode cut = objectMapper.readTree("""
                {"candidates":[{"finishReason":"MAX_TOKENS","content":{"parts":[{"text":"[{\\"title\\": \\"dở"}]}}]}""");
        assertThatThrownBy(() -> GeminiAiClient.extractText(cut, "m"))
                .isInstanceOf(GeminiAiClient.DeterministicResponseException.class);

        JsonNode empty = objectMapper.readTree("{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{}}]}");
        assertThatThrownBy(() -> GeminiAiClient.extractText(empty, "m"))
                .isInstanceOf(GeminiAiClient.EmptyResponseException.class);
    }

    @Test
    @DisplayName("Không có GEMINI_API_KEY nhưng có GROQ_API_KEY → chỉ gọi Groq")
    void onlyGroqConfigured() throws Exception {
        ReflectionTestUtils.setField(gemini, "apiKey", "");
        when(groq.isConfigured()).thenReturn(true);
        when(groq.generate("p")).thenReturn("[]");

        assertThat(gemini.isConfigured()).isTrue();
        assertThat(gemini.generate("p")).isEqualTo("[]");
        verify(gemini, never()).callModel(any(), anyString(), anyMap());
    }

    @Test
    @DisplayName("Không có key nào → null, isConfigured false")
    void nothingConfigured() {
        ReflectionTestUtils.setField(gemini, "apiKey", "");
        when(groq.isConfigured()).thenReturn(false);

        assertThat(gemini.isConfigured()).isFalse();
        assertThat(gemini.generate("p")).isNull();
    }

    @Test
    @DisplayName("Ghi âm: Gemini 503 → Groq Whisper chép từng file")
    void audio_fallsBackToWhisper() throws Exception {
        when(groq.isConfigured()).thenReturn(true);
        doThrow(overloaded()).when(gemini).callModel(any(), anyString(), anyMap());
        List<GeminiAiClient.AudioInput> inputs = List.of(
                new GeminiAiClient.AudioInput("File 1", "audio/webm", new byte[]{1}));
        when(groq.transcribeAudio(inputs)).thenReturn("[]");

        assertThat(gemini.transcribeAudio(inputs, "prompt")).isEqualTo("[]");
        verify(groq).transcribeAudio(inputs);
    }

    @Test
    @DisplayName("Whisper: gộp segment theo fileIndex, bỏ đoạn im lặng và câu bịa kiểu YouTube")
    void whisper_mergesAndFiltersSegments() throws Exception {
        GroqAiClient real = spy(new GroqAiClient(objectMapper));
        List<GeminiAiClient.AudioInput> inputs = List.of(
                new GeminiAiClient.AudioInput("File 1", "audio/webm", new byte[]{1}),
                new GeminiAiClient.AudioInput("File 2", "audio/ogg", new byte[]{2}));
        doReturn("""
                {"segments": [
                  {"start": 1.5, "text": " Mình sẽ làm API đăng nhập ", "no_speech_prob": 0.01},
                  {"start": 9.0, "text": "Hãy subscribe cho kênh Ghiền Mì Gõ", "no_speech_prob": 0.2},
                  {"start": 12.0, "text": "ừm", "no_speech_prob": 0.9}
                ]}""").when(real).transcribeOne(inputs.get(0), 1);
        doReturn("""
                {"segments": [{"start": 3.0, "text": "Subscribe topic websocket trước nhé", "no_speech_prob": 0.05}]}
                """).when(real).transcribeOne(inputs.get(1), 2);

        JsonNode out = objectMapper.readTree(real.transcribeAudio(inputs));

        assertThat(out).hasSize(2);
        assertThat(out.get(0).path("fileIndex").asInt()).isEqualTo(1);
        assertThat(out.get(0).path("startSec").asDouble()).isEqualTo(1.5);
        assertThat(out.get(0).path("text").asText()).isEqualTo("Mình sẽ làm API đăng nhập");
        assertThat(out.get(1).path("fileIndex").asInt()).isEqualTo(2);
        assertThat(out.get(1).path("text").asText()).startsWith("Subscribe topic");
    }

    @Test
    @DisplayName("Đuôi file gửi Groq theo MIME")
    void extensionFromMime() {
        assertThat(GroqAiClient.extension("audio/webm")).isEqualTo("webm");
        assertThat(GroqAiClient.extension("audio/ogg")).isEqualTo("ogg");
        assertThat(GroqAiClient.extension("audio/mp4")).isEqualTo("m4a");
    }
}

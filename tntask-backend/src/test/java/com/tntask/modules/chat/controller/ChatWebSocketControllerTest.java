package com.tntask.modules.chat.controller;

import com.tntask.common.exception.AppException;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.chat.dto.ChatSendErrorResponse;
import com.tntask.modules.chat.dto.SendMessageRequest;
import com.tntask.modules.chat.service.ChatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.Message;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatWebSocketControllerTest {

    @Mock
    private ChatService chatService;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private ChatWebSocketController controller;

    private UUID userId;
    private UsernamePasswordAuthenticationToken principal;
    private SendMessageRequest request;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        UserPrincipal userPrincipal = mock(UserPrincipal.class);
        lenient().when(userPrincipal.getId()).thenReturn(userId);
        principal = new UsernamePasswordAuthenticationToken(userPrincipal, null, java.util.List.of());
        request = SendMessageRequest.builder()
                .projectId(UUID.randomUUID()).content("xin chào").clientMessageId("c-1").build();
    }

    @Test
    @DisplayName("#32: lỗi nghiệp vụ khi gửi tin được trả về /user/queue/errors kèm clientMessageId")
    void handleSendMessage_ServiceThrowsAppException_SendsErrorToUser() {
        when(chatService.sendMessage(eq(userId), any()))
                .thenThrow(new AppException("Dự án đã được lưu trữ", HttpStatus.BAD_REQUEST));

        controller.handleSendMessage(request, principal);

        verify(messagingTemplate).convertAndSendToUser(principal.getName(), "/queue/errors",
                new ChatSendErrorResponse("c-1", "Dự án đã được lưu trữ"));
    }

    @Test
    @DisplayName("#32: lỗi bất ngờ trả thông báo chung, không ném ra ngoài")
    void handleSendMessage_UnexpectedException_SendsGenericError() {
        when(chatService.sendMessage(eq(userId), any())).thenThrow(new IllegalStateException("db down"));

        controller.handleSendMessage(request, principal);

        verify(messagingTemplate).convertAndSendToUser(principal.getName(), "/queue/errors",
                new ChatSendErrorResponse("c-1", "Không gửi được tin nhắn, vui lòng thử lại"));
    }

    // ===== #72: lỗi xảy ra ngoài khối try (chuyển đổi payload, @Valid, danh tính) =====

    private Message<byte[]> rawFrame(String body) {
        return MessageBuilder.withPayload(body.getBytes(StandardCharsets.UTF_8)).build();
    }

    @Test
    void handleUnhandledException_ConversionError_SendsInvalidPayloadWithClientId() {
        controller.handleUnhandledException(new MessageConversionException("bad uuid"), principal,
                rawFrame("{\"clientMessageId\":\"c-9\",\"projectId\":\"khong-phai-uuid\"}"));

        verify(messagingTemplate).convertAndSendToUser(principal.getName(), "/queue/errors",
                new ChatSendErrorResponse("c-9", "Dữ liệu tin nhắn không hợp lệ"));
    }

    @Test
    void handleUnhandledException_NonJsonPayload_SendsErrorWithNullClientId() {
        controller.handleUnhandledException(new MessageConversionException("bad json"), principal, rawFrame("abc"));

        verify(messagingTemplate).convertAndSendToUser(principal.getName(), "/queue/errors",
                new ChatSendErrorResponse(null, "Dữ liệu tin nhắn không hợp lệ"));
    }

    @Test
    void handleUnhandledException_AppException_UsesItsMessage() {
        controller.handleUnhandledException(
                new AppException("Không thể nhận diện danh tính người gửi", HttpStatus.UNAUTHORIZED), principal,
                rawFrame("{\"clientMessageId\":\"c-2\"}"));

        verify(messagingTemplate).convertAndSendToUser(principal.getName(), "/queue/errors",
                new ChatSendErrorResponse("c-2", "Không thể nhận diện danh tính người gửi"));
    }

    @Test
    void handleUnhandledException_NoPrincipal_SendsNothing() {
        controller.handleUnhandledException(new MessageConversionException("bad"), null, rawFrame("{}"));

        verifyNoInteractions(messagingTemplate);
    }
}

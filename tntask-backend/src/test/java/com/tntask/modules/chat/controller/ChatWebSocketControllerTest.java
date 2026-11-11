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
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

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
}

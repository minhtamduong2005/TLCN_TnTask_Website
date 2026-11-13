package com.tntask.modules.chat.controller;

import com.tntask.common.exception.AppException;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.chat.dto.ChatSendErrorResponse;
import com.tntask.modules.chat.dto.SendMessageRequest;
import com.tntask.modules.chat.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.UUID;

/**
 * ChatWebSocketController — tiếp nhận các frame tin nhắn STOMP từ client gửi lên /app/chat.send (WBS 2.3).
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    static final String ERROR_QUEUE = "/queue/errors";
    static final String GENERIC_SEND_ERROR = "Không gửi được tin nhắn, vui lòng thử lại";

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/chat.send")
    public void handleSendMessage(@Payload @Valid SendMessageRequest request, Principal principal) {
        if (principal == null) {
            log.warn("STOMP /chat.send: Principal is null");
            throw new AppException("Yêu cầu xác thực danh tính trước khi gửi tin nhắn", HttpStatus.UNAUTHORIZED);
        }

        UUID senderId = extractSenderId(principal);
        try {
            chatService.sendMessage(senderId, request);
        } catch (AppException e) {
            // #32: báo lỗi riêng cho người gửi để client bỏ trạng thái "đang gửi" của tin lạc quan
            sendError(principal, request, e.getMessage());
        } catch (RuntimeException e) {
            log.error("STOMP /chat.send lỗi bất ngờ của user {}: {}", senderId, e.getMessage(), e);
            sendError(principal, request, GENERIC_SEND_ERROR);
        }
    }

    private void sendError(Principal principal, SendMessageRequest request, String message) {
        messagingTemplate.convertAndSendToUser(principal.getName(), ERROR_QUEUE,
                new ChatSendErrorResponse(request.getClientMessageId(), message));
    }

    private UUID extractSenderId(Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof UserPrincipal userPrincipal) {
            return userPrincipal.getId();
        }
        throw new AppException("Không thể nhận diện danh tính người gửi", HttpStatus.UNAUTHORIZED);
    }
}

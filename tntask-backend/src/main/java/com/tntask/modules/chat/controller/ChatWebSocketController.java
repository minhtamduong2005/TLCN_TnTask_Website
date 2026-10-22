package com.tntask.modules.chat.controller;

import com.tntask.common.exception.AppException;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.chat.dto.SendMessageRequest;
import com.tntask.modules.chat.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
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

    private final ChatService chatService;

    @MessageMapping("/chat.send")
    public void handleSendMessage(@Payload @Valid SendMessageRequest request, Principal principal) {
        if (principal == null) {
            log.warn("STOMP /chat.send: Principal is null");
            throw new AppException("Yêu cầu xác thực danh tính trước khi gửi tin nhắn", HttpStatus.UNAUTHORIZED);
        }

        UUID senderId = extractSenderId(principal);
        chatService.sendMessage(senderId, request);
    }

    private UUID extractSenderId(Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof UserPrincipal userPrincipal) {
            return userPrincipal.getId();
        }
        throw new AppException("Không thể nhận diện danh tính người gửi", HttpStatus.UNAUTHORIZED);
    }
}

package com.tntask.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocketConfig — Cấu hình STOMP WebSocket Message Broker cho Kanban Board, Chatting và Thông báo thời gian thực.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor webSocketAuthInterceptor;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Hỗ trợ WebSocket thuần
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*");

        // Hỗ trợ SockJS fallback cho các trình duyệt hoặc proxy chặn WebSocket thuần
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();

        // Endpoint WebSocket thuần (raw)
        registry.addEndpoint("/ws-raw")
                .setAllowedOriginPatterns("*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Prefix cho các channel broadcast công khai (/topic) và tin nhắn riêng (/queue)
        registry.enableSimpleBroker("/topic", "/queue");

        // Prefix cho các message gửi từ client lên server (@MessageMapping)
        registry.setApplicationDestinationPrefixes("/app");

        // Prefix định tuyến riêng cho từng người dùng (ví dụ: /user/queue/notifications)
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // Đăng ký interceptor xác thực JWT và kiểm tra quyền truy cập SUBSCRIBE
        registration.interceptors(webSocketAuthInterceptor);
    }
}

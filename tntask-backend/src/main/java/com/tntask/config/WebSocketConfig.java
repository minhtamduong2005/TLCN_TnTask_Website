package com.tntask.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocketConfig — Cấu hình STOMP WebSocket Message Broker (SRS Mục 3.6.2 FR-KANBAN-03).
 * Hỗ trợ đồng bộ Kanban Board và Chat theo thời gian thực giữa các thành viên dự án.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Cho phép gửi các thông điệp đến client qua topic (broadcast) và queue (private)
        config.enableSimpleBroker("/topic", "/queue");
        // Tiền tố cho các message client gửi lên server
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Endpoint SockJS cho trình duyệt web (dùng trong Vite frontend)
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS();

        // Endpoint WebSocket thuần (raw)
        registry.addEndpoint("/ws-raw")
                .setAllowedOriginPatterns("*");
    }
}

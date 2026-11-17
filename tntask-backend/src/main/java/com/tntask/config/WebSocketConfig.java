package com.tntask.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;

/**
 * WebSocketConfig — Cấu hình STOMP WebSocket Message Broker cho Kanban Board, Chatting và Thông báo thời gian thực.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor webSocketAuthInterceptor;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    /** Origin được phép mở WebSocket (cùng nguồn với CORS: app.cors.allowed-origins). */
    @Value("${app.cors.allowed-origins:http://localhost:3000}")
    private String[] allowedOrigins;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Hỗ trợ WebSocket thuần
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(allowedOrigins);

        // Hỗ trợ SockJS fallback cho các trình duyệt hoặc proxy chặn WebSocket thuần
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(allowedOrigins)
                .withSockJS();

        // Endpoint WebSocket thuần (raw)
        registry.addEndpoint("/ws-raw")
                .setAllowedOriginPatterns(allowedOrigins);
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

    /**
     * #50: Ghi nhận phiên WebSocket (id trùng simpSessionId của STOMP) để đóng được khi user mất quyền.
     */
    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.addDecoratorFactory(handler -> new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                webSocketSessionRegistry.register(session);
                super.afterConnectionEstablished(session);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) throws Exception {
                webSocketSessionRegistry.unregister(session.getId());
                super.afterConnectionClosed(session, closeStatus);
            }
        });
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // Đăng ký interceptor xác thực JWT và kiểm tra quyền truy cập SUBSCRIBE
        registration.interceptors(webSocketAuthInterceptor);
    }
}

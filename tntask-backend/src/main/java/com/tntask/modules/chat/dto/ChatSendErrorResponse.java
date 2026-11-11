package com.tntask.modules.chat.dto;

/**
 * #32: Lỗi gửi tin qua STOMP, trả về riêng người gửi tại /user/queue/errors.
 * clientMessageId giúp client xác định tin nhắn lạc quan nào bị lỗi.
 */
public record ChatSendErrorResponse(String clientMessageId, String message) {
}

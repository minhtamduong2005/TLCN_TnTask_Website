package com.tntask.modules.auth.service;

/**
 * Dịch vụ gửi email thông báo của hệ thống TnTask (FR-AUTH-06).
 */
public interface EmailService {

    /**
     * Gửi email chứa liên kết đặt lại mật khẩu.
     *
     * @param toEmail       địa chỉ email người nhận
     * @param recipientName họ tên người nhận
     * @param resetToken    token đặt lại mật khẩu (thời hạn 15 phút)
     */
    void sendPasswordResetEmail(String toEmail, String recipientName, String resetToken);
}

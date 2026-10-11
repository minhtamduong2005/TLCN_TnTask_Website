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

    /**
     * Gửi email mời tham gia Không gian làm việc (FR-WS-06).
     *
     * @param toEmail       địa chỉ email người nhận
     * @param inviterName   họ tên người mời
     * @param workspaceName tên Không gian làm việc
     * @param role          vai trò được chỉ định
     * @param inviteToken   mã token lời mời (thời hạn 7 ngày)
     */
    void sendWorkspaceInvitationEmail(String toEmail, String inviterName, String workspaceName, com.tntask.modules.workspace.entity.WorkspaceRole role, String inviteToken);
}

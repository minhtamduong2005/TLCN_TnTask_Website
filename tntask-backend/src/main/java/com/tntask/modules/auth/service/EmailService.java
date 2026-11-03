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

    /**
     * Gửi email nhắc nhở hạn chót công việc sắp tới trước 24 giờ (FR-NOTI-01).
     *
     * @param toEmail       địa chỉ email người nhận
     * @param recipientName họ tên người nhận
     * @param taskTitle     tiêu đề công việc
     * @param projectName   tên dự án chứa công việc
     * @param deadline      chuỗi ngày hạn chót
     * @param priority      mức độ ưu tiên của công việc
     * @param taskUrl       liên kết trực tiếp để mở công việc trên giao diện web
     */
    void sendTaskDeadlineReminderEmail(String toEmail, String recipientName, String taskTitle, String projectName, String deadline, String priority, String taskUrl);
}

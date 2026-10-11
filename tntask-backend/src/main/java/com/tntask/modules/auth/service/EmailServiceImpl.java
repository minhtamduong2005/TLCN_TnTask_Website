package com.tntask.modules.auth.service;

import com.tntask.modules.workspace.entity.WorkspaceRole;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Slf4j
@Service
public class EmailServiceImpl implements EmailService {

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${app.mail.from:noreply@tntask.dev}")
    private String mailFrom;

    @Value("${app.frontend.url:http://localhost:3000}")
    private String frontendUrl;

    @Async("mailTaskExecutor")
    @Override
    public void sendPasswordResetEmail(String toEmail, String recipientName, String resetToken) {
        String resetUrl = frontendUrl + "/reset-password?token=" + resetToken;

        if (mailSender == null || mailUsername == null || mailUsername.isBlank()) {
            log.warn("[EmailService] SMTP chưa được cấu hình (SPRING_MAIL_USERNAME trống). Bỏ qua gửi email đến: {}", toEmail);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );

            String sender = (mailUsername != null && !mailUsername.isBlank()) ? mailUsername.trim() : mailFrom;
            helper.setFrom(sender, "TnTask Team");
            helper.setTo(toEmail);
            helper.setSubject("Đặt lại mật khẩu tài khoản TnTask của bạn");

            String htmlContent = buildResetPasswordHtml(recipientName, resetUrl);
            helper.setText(htmlContent, true);

            mailSender.send(message);
            log.info("[EmailService] Đã gửi thành công email đặt lại mật khẩu đến: {}", toEmail);
        } catch (MessagingException e) {
            log.error("[EmailService] Lỗi khi tạo MIME message đặt lại mật khẩu cho {}: {}", toEmail, e.getMessage(), e);
        } catch (Exception e) {
            log.error("[EmailService] Lỗi khi gửi email đặt lại mật khẩu qua SMTP cho {}: {}", toEmail, e.getMessage(), e);
        }
    }

    @Async("mailTaskExecutor")
    @Override
    public void sendWorkspaceInvitationEmail(String toEmail, String inviterName, String workspaceName, WorkspaceRole role, String inviteToken) {
        String inviteUrl = frontendUrl + "/workspace/invitations/" + inviteToken + "/accept";

        String roleDisplayName = switch (role) {
            case PROJECT_MANAGER -> "Quản lý dự án (Project Manager)";
            case OWNER -> "Chủ sở hữu (Owner)";
            default -> "Thành viên dự án (Project Member)";
        };

        if (mailSender == null || mailUsername == null || mailUsername.isBlank()) {
            log.warn("[EmailService] SMTP chưa được cấu hình (SPRING_MAIL_USERNAME trống). Bỏ qua gửi email mời workspace đến: {}", toEmail);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );

            String sender = (mailUsername != null && !mailUsername.isBlank()) ? mailUsername.trim() : mailFrom;
            helper.setFrom(sender, "TnTask Team");
            helper.setTo(toEmail);
            helper.setSubject("[TnTask] Lời mời tham gia Không gian làm việc: " + workspaceName);

            String htmlContent = buildWorkspaceInvitationHtml(inviterName, workspaceName, roleDisplayName, inviteUrl);
            helper.setText(htmlContent, true);

            mailSender.send(message);
            log.info("[EmailService] Đã gửi thành công email lời mời Workspace '{}' đến: {}", workspaceName, toEmail);
        } catch (MessagingException e) {
            log.error("[EmailService] Lỗi khi tạo MIME message mời Workspace cho {}: {}", toEmail, e.getMessage(), e);
        } catch (Exception e) {
            log.error("[EmailService] Lỗi khi gửi email mời Workspace qua SMTP cho {}: {}", toEmail, e.getMessage(), e);
        }
    }

    private String buildResetPasswordHtml(String name, String resetUrl) {
        return """
            <!DOCTYPE html>
            <html lang="vi">
            <head>
              <meta charset="UTF-8">
              <style>
                body { margin: 0; padding: 0; background-color: #fff8f6; font-family: 'Plus Jakarta Sans', Arial, sans-serif; color: #211a18; }
                .container { max-width: 560px; margin: 30px auto; background: #ffffff; border-radius: 12px; border: 1px solid #d4c3bb; overflow: hidden; }
                .header { background: #412819; padding: 24px; text-align: center; color: #ffffff; }
                .header h1 { margin: 0; font-size: 20px; font-weight: 600; letter-spacing: 0.5px; }
                .content { padding: 32px 28px; line-height: 1.6; }
                .btn-container { text-align: center; margin: 28px 0; }
                .btn { display: inline-block; background-color: #5a3e2d; color: #ffffff !important; padding: 12px 32px; border-radius: 6px; text-decoration: none; font-weight: 600; font-size: 14px; }
                .note { font-size: 12px; color: #82746e; border-top: 1px solid #ede0dc; padding-top: 16px; margin-top: 24px; }
                .link-fallback { word-break: break-all; color: #755844; font-size: 13px; }
              </style>
            </head>
            <body>
              <div class="container">
                <div class="header">
                  <h1>TnTask Workspace</h1>
                </div>
                <div class="content">
                  <p>Xin chào <strong>%s</strong>,</p>
                  <p>Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn trên TnTask.</p>
                  <p>Vui lòng bấm vào nút bên dưới để tiến hành đặt mật khẩu mới:</p>
                  
                  <div class="btn-container">
                    <a href="%s" class="btn" target="_blank">Đặt lại mật khẩu</a>
                  </div>
                  
                  <p>Hoặc bạn có thể sao chép liên kết sau vào trình duyệt:</p>
                  <p class="link-fallback"><a href="%s">%s</a></p>
                  
                  <div class="note">
                    <p>• <strong>Lưu ý:</strong> Liên kết này chỉ có hiệu lực trong vòng <strong>15 phút</strong> vì lý do bảo mật.</p>
                    <p>• Nếu bạn không yêu cầu đặt lại mật khẩu, xin hãy bỏ qua email này. Tài khoản của bạn vẫn được an toàn.</p>
                  </div>
                </div>
              </div>
            </body>
            </html>
            """.formatted(name != null ? name : "bạn", resetUrl, resetUrl, resetUrl);
    }

    private String buildWorkspaceInvitationHtml(String inviterName, String workspaceName, String roleDisplayName, String inviteUrl) {
        return """
            <!DOCTYPE html>
            <html lang="vi">
            <head>
              <meta charset="UTF-8">
              <style>
                body { margin: 0; padding: 0; background-color: #fff8f6; font-family: 'Plus Jakarta Sans', Arial, sans-serif; color: #211a18; }
                .container { max-width: 580px; margin: 30px auto; background: #ffffff; border-radius: 12px; border: 1px solid #d4c3bb; overflow: hidden; box-shadow: 0 4px 12px rgba(65, 40, 25, 0.05); }
                .header { background: #412819; padding: 26px; text-align: center; color: #ffffff; }
                .header h1 { margin: 0; font-size: 22px; font-weight: 700; letter-spacing: 0.5px; }
                .content { padding: 32px 30px; line-height: 1.6; font-size: 15px; }
                .highlight-box { background: #fbf0ec; border-left: 4px solid #8f4c28; padding: 14px 18px; border-radius: 6px; margin: 20px 0; }
                .highlight-box p { margin: 4px 0; }
                .btn-container { text-align: center; margin: 30px 0; }
                .btn { display: inline-block; background-color: #8f4c28; color: #ffffff !important; padding: 13px 36px; border-radius: 8px; text-decoration: none; font-weight: 600; font-size: 15px; }
                .note { font-size: 13px; color: #82746e; border-top: 1px solid #ede0dc; padding-top: 18px; margin-top: 26px; }
                .link-fallback { word-break: break-all; color: #755844; font-size: 13px; }
              </style>
            </head>
            <body>
              <div class="container">
                <div class="header">
                  <h1>TnTask Workspace</h1>
                </div>
                <div class="content">
                  <p>Xin chào,</p>
                  <p><strong>%s</strong> đã mời bạn cùng tham gia làm việc trên nền tảng <strong>TnTask</strong>.</p>
                  
                  <div class="highlight-box">
                    <p>📂 <strong>Không gian làm việc:</strong> %s</p>
                    <p>🏷️ <strong>Vai trò được chỉ định:</strong> %s</p>
                  </div>

                  <p>Vui lòng bấm vào nút bên dưới để chấp nhận lời mời và truy cập vào Không gian làm việc:</p>
                  
                  <div class="btn-container">
                    <a href="%s" class="btn" target="_blank">Chấp nhận lời mời</a>
                  </div>
                  
                  <p>Hoặc bạn có thể sao chép liên kết trực tiếp sau vào trình duyệt:</p>
                  <p class="link-fallback"><a href="%s">%s</a></p>
                  
                  <div class="note">
                    <p>• <strong>Thời hạn:</strong> Lời mời này có hiệu lực trong vòng <strong>7 ngày</strong>.</p>
                    <p>• Nếu bạn chưa có tài khoản TnTask với email này, bạn chỉ cần đăng ký tài khoản với chính email này để tham gia.</p>
                    <p>• Nếu bạn không mong đợi lời mời này, bạn có thể yên tâm bỏ qua email này.</p>
                  </div>
                </div>
              </div>
            </body>
            </html>
            """.formatted(
                inviterName != null ? inviterName : "Một đồng nghiệp",
                workspaceName,
                roleDisplayName,
                inviteUrl,
                inviteUrl,
                inviteUrl
        );
    }
}

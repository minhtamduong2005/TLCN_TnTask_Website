package com.tntask.modules.auth.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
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

    @Override
    public void sendPasswordResetEmail(String toEmail, String recipientName, String resetToken) {
        String resetUrl = frontendUrl + "/reset-password?token=" + resetToken;

        // In ra console log để developer / tester có thể click ngay khi test local
        log.info("================================================================================");
        log.info("[TnTask Mail] ĐÃ TẠO LIÊN KẾT ĐẶT LẠI MẬT KHẨU CHO: {}", toEmail);
        log.info("URL: {}", resetUrl);
        log.info("Thời hạn hiệu lực: 15 phút (theo SRS FR-AUTH-06)");
        log.info("================================================================================");

        // Nếu chưa cấu hình username gửi mail trong .env / application.yml, dừng lại ở việc log link
        if (mailSender == null || mailUsername == null || mailUsername.isBlank()) {
            log.warn("[TnTask Mail] Chưa cấu hình tài khoản SMTP (SPRING_MAIL_USERNAME trống). " +
                    "Email chưa được gửi qua mạng Internet nhưng liên kết reset đã được hiển thị ở log phía trên.");
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, StandardCharsets.UTF_8.name());

            String sender = (mailFrom != null && !mailFrom.isBlank()) ? mailFrom : mailUsername;
            helper.setFrom(sender, "TnTask Team");
            helper.setTo(toEmail);
            helper.setSubject("Đặt lại mật khẩu tài khoản TnTask của bạn");

            String htmlContent = buildResetPasswordHtml(recipientName, resetUrl);
            helper.setText(htmlContent, true);

            mailSender.send(message);
            log.info("[TnTask Mail] Đã gửi thành công email đặt lại mật khẩu đến: {}", toEmail);
        } catch (MessagingException e) {
            log.error("[TnTask Mail] Lỗi khi tạo email đặt lại mật khẩu: {}", e.getMessage());
        } catch (Exception e) {
            log.error("[TnTask Mail] Không thể gửi email qua SMTP: {}", e.getMessage());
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
}

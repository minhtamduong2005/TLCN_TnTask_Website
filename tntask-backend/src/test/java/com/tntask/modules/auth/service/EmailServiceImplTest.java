package com.tntask.modules.auth.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTest {

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private EmailServiceImpl emailService;

    private MimeMessage mimeMessage;

    @BeforeEach
    void setUp() {
        mimeMessage = new MimeMessage((Session) null);
        ReflectionTestUtils.setField(emailService, "mailUsername", "noreply@tntask.dev");
        ReflectionTestUtils.setField(emailService, "mailFrom", "noreply@tntask.dev");
        ReflectionTestUtils.setField(emailService, "mailSenderName", "TnTask Team");
        ReflectionTestUtils.setField(emailService, "frontendUrl", "https://tntask.duckdns.org");
    }

    @Test
    @DisplayName("Bỏ qua gửi email khi SPRING_MAIL_USERNAME trống")
    void skipSendingWhenMailUsernameBlank() {
        ReflectionTestUtils.setField(emailService, "mailUsername", "   ");

        emailService.sendPasswordResetEmail("u@tntask.dev", "User", "tok");
        emailService.sendWorkspaceInvitationEmail("u@tntask.dev", "Admin", "WS", WorkspaceRole.PROJECT_MEMBER, "inv");
        emailService.sendTaskDeadlineReminderEmail("u@tntask.dev", "User", "Task", "Proj", "2026-12-01", "HIGH", "https://app/t/1");

        verify(mailSender, never()).createMimeMessage();
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName("Không có SMTP: liên kết đặt lại mật khẩu và liên kết mời được in ra log")
    void skipSendingWhenMailUsernameBlank_LogsLinks() {
        ReflectionTestUtils.setField(emailService, "mailUsername", "");
        Logger logger = (Logger) LoggerFactory.getLogger(EmailServiceImpl.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            emailService.sendPasswordResetEmail("u@tntask.dev", "User", "tok-123");
            emailService.sendWorkspaceInvitationEmail("u@tntask.dev", "Admin", "WS", WorkspaceRole.PROJECT_MEMBER, "inv-456");

            List<String> logs = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
            assertTrue(logs.stream().anyMatch(m -> m.contains("https://tntask.duckdns.org/reset-password?token=tok-123")));
            assertTrue(logs.stream().anyMatch(m -> m.contains("https://tntask.duckdns.org/workspace/invitations/inv-456/accept")));
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    @DisplayName("FR-AUTH-06: Gửi email đặt lại mật khẩu chứa liên kết reset")
    void sendPasswordResetEmail_Success() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendPasswordResetEmail("user@tntask.dev", "Lê Vĩnh Thụy", "reset-123");

        verify(mailSender).send(mimeMessage);
        assertEquals("Đặt lại mật khẩu tài khoản TnTask của bạn", mimeMessage.getSubject());
    }

    @Test
    @DisplayName("FR-WS-06: Gửi email mời tham gia Workspace với các vai trò khác nhau")
    void sendWorkspaceInvitationEmail_AllRolesSuccess() throws Exception {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));

        emailService.sendWorkspaceInvitationEmail("a@tntask.dev", "Tâm", "TnTask", WorkspaceRole.PROJECT_MANAGER, "t1");
        emailService.sendWorkspaceInvitationEmail("b@tntask.dev", null, "TnTask", WorkspaceRole.OWNER, "t2");
        emailService.sendWorkspaceInvitationEmail("c@tntask.dev", "Thụy", "TnTask", WorkspaceRole.PROJECT_MEMBER, "t3");

        verify(mailSender, times(3)).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName("Nhắc hạn chót: Gửi email HTML nhắc việc với các mức độ ưu tiên")
    void sendTaskDeadlineReminderEmail_PrioritiesSuccess() {
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage((Session) null));

        emailService.sendTaskDeadlineReminderEmail("a@tntask.dev", "Thụy", "Deploy", "TnTask", "2026-12-02", "HIGH", "https://app/1");
        emailService.sendTaskDeadlineReminderEmail("b@tntask.dev", null, "Docs", "TnTask", "2026-12-02", "LOW", "https://app/2");
        emailService.sendTaskDeadlineReminderEmail("c@tntask.dev", "Tâm", "Review", "TnTask", "2026-12-02", null, "https://app/3");

        verify(mailSender, times(3)).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName("#105: Tên workspace và người mời được thoát ký tự HTML trong email mời")
    void sendWorkspaceInvitationEmail_EscapesHtml() throws Exception {
        MimeMessage message = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(message);

        emailService.sendWorkspaceInvitationEmail("a@tntask.dev", "<b>Kẻ lừa</b>",
                "<a href=\"https://evil.example\">Bấm vào</a>", WorkspaceRole.PROJECT_MEMBER, "t1");

        String body = bodyOf(message.getContent());
        assertFalse(body.contains("<a href=\"https://evil.example\">"));
        assertFalse(body.contains("<b>Kẻ lừa</b>"));
        assertTrue(body.contains("&lt;a href=&quot;https://evil.example&quot;&gt;"));
    }

    @Test
    @DisplayName("#105: Tiêu đề task và tên dự án được thoát ký tự HTML trong email nhắc hạn")
    void sendTaskDeadlineReminderEmail_EscapesHtml() throws Exception {
        MimeMessage message = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(message);

        emailService.sendTaskDeadlineReminderEmail("a@tntask.dev", "User", "<script>x()</script>", "P&Q",
                "2026-12-02", "HIGH", "https://app/1");

        String body = bodyOf(message.getContent());
        assertFalse(body.contains("<script>x()</script>"));
        assertTrue(body.contains("&lt;script&gt;x()&lt;/script&gt;"));
        assertTrue(body.contains("P&amp;Q"));
    }

    private static String bodyOf(Object content) throws Exception {
        if (content instanceof String s) {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        if (content instanceof jakarta.mail.Multipart mp) {
            for (int i = 0; i < mp.getCount(); i++) {
                sb.append(bodyOf(mp.getBodyPart(i).getContent()));
            }
        }
        return sb.toString();
    }

    @Test
    @DisplayName("Lỗi SMTP không ném exception làm hỏng luồng chính")
    void smtpFailure_CaughtSafely() {
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(MimeMessage.class));

        assertDoesNotThrow(() -> emailService.sendPasswordResetEmail("u@tntask.dev", "User", "tok"));
        assertDoesNotThrow(() -> emailService.sendWorkspaceInvitationEmail("u@tntask.dev", "User", "WS", WorkspaceRole.PROJECT_MEMBER, "tok"));
        assertDoesNotThrow(() -> emailService.sendTaskDeadlineReminderEmail("u@tntask.dev", "User", "Task", "Proj", "2026-12-01", "MEDIUM", "https://app"));
    }
}

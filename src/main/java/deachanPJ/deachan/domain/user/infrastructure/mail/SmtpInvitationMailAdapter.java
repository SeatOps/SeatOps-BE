package deachanPJ.deachan.domain.user.infrastructure.mail;

import deachanPJ.deachan.domain.user.domain.model.AdminInvitation;
import deachanPJ.deachan.domain.user.domain.model.InvitationMail;
import deachanPJ.deachan.domain.user.domain.repository.InvitationMailPort;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.io.UnsupportedEncodingException;
import java.util.Locale;

@Component
public class SmtpInvitationMailAdapter implements InvitationMailPort {

    private static final String SENDER_NAME = "SeatOps";

    private final JavaMailSender mailSender;
    private final ITemplateEngine templateEngine;
    private final String frontendBaseUrl;
    private final String from;

    public SmtpInvitationMailAdapter(
            JavaMailSender mailSender,
            ITemplateEngine templateEngine,
            @Value("${app.frontend-base-url}") String frontendBaseUrl,
            @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        // 끝의 / 제거 (링크에 // 방지)
        this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
        this.from = from;
    }

    @Override
    public void send(InvitationMail mail) {
        Context context = new Context(Locale.KOREA);
        context.setVariable("academyName", mail.academyName());
        context.setVariable("name", mail.name());
        context.setVariable("username", mail.username());
        context.setVariable("inviteUrl", frontendBaseUrl + "/invitations/accept?token=" + mail.token());
        context.setVariable("expiresInHours", AdminInvitation.VALID_FOR.toHours());
        String html = templateEngine.process("mail/admin-invitation", context);

        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(from, SENDER_NAME);
            helper.setTo(mail.to());
            helper.setSubject("[" + mail.academyName() + "] 관리자 초대");
            helper.setText(html, true);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailPreparationException(e);
        }
        mailSender.send(message);
    }
}

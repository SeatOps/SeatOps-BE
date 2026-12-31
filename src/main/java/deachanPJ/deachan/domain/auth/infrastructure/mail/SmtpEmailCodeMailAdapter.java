package deachanPJ.deachan.domain.auth.infrastructure.mail;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodeMail;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePolicy;
import deachanPJ.deachan.domain.auth.domain.repository.EmailCodeMailPort;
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
public class SmtpEmailCodeMailAdapter implements EmailCodeMailPort {

    private static final String SENDER_NAME = "SeatOps";

    private final JavaMailSender mailSender;
    private final ITemplateEngine templateEngine;
    private final String from;

    public SmtpEmailCodeMailAdapter(
            JavaMailSender mailSender, ITemplateEngine templateEngine, @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.from = from;
    }

    @Override
    public void send(EmailCodeMail mail) {
        Context context = new Context(Locale.KOREA);
        context.setVariable("academyName", mail.academyName());
        context.setVariable("purposeLabel", mail.purpose().getLabel());
        context.setVariable("code", mail.code());
        context.setVariable("expiresInMinutes", EmailCodePolicy.TTL.toMinutes());
        String html = templateEngine.process("mail/email-code", context);
        String academy = mail.academyName() == null ? SENDER_NAME : mail.academyName();

        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(from, SENDER_NAME);
            helper.setTo(mail.to());
            helper.setSubject("[" + academy + "] " + mail.purpose().getLabel() + " 인증번호");
            helper.setText(html, true);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailPreparationException(e);
        }
        mailSender.send(message);
    }
}

package deachanPJ.deachan.domain.user.infrastructure.mail;

import deachanPJ.deachan.domain.user.domain.model.InvitationMail;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SmtpInvitationMailAdapterTest {

    @Test
    void send_buildsLinkWithoutDoubleSlash_andEscapesName() throws Exception {
        JavaMailSender sender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        given(sender.createMimeMessage()).willReturn(message);

        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        new SmtpInvitationMailAdapter(sender, engine, "https://gymjjak.site/", "no-reply@localhost")
                .send(new InvitationMail("admin@example.com", "대찬학원", "<b>김</b>", "ytadmin", "abc"));

        verify(sender).send(message);
        assertThat(message.getSubject()).isEqualTo("[대찬학원] 관리자 초대");
        assertThat((String) message.getContent())
                .contains("https://gymjjak.site/invitations/accept?token=abc")
                .contains("&lt;b&gt;김&lt;/b&gt;")
                .contains(">24</span>");
    }
}

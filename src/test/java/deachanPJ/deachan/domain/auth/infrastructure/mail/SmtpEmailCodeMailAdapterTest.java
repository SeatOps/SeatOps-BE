package deachanPJ.deachan.domain.auth.infrastructure.mail;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodeMail;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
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

class SmtpEmailCodeMailAdapterTest {

    @Test
    void send_buildsSubjectAndBody() throws Exception {
        MimeMessage message = send("대찬학원", EmailCodePurpose.PASSWORD_RESET);

        assertThat(message.getSubject()).isEqualTo("[대찬학원] 비밀번호 재설정 인증번호");
        assertThat((String) message.getContent())
                .contains("대찬학원", "비밀번호 재설정", "731058", ">5</span>")
                // 템플릿 기본 번호가 남으면 치환 누락
                .doesNotContain("482913");
        assertThat(message.getFrom()[0].toString()).isEqualTo("SeatOps <no-reply@localhost>");
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("hong@example.com");
        assertThat(send("대찬학원", EmailCodePurpose.CHANGE_EMAIL).getSubject())
                .isEqualTo("[대찬학원] 이메일 변경 인증번호");
    }

    @Test
    void send_withoutAcademy_usesServiceName() throws Exception {
        MimeMessage message = send(null, EmailCodePurpose.FIND_LOGIN_ID);

        assertThat(message.getSubject()).isEqualTo("[SeatOps] 아이디 찾기 인증번호");
        assertThat((String) message.getContent()).contains("SeatOps").doesNotContain("null");
    }

    @Test
    void send_escapesAcademyName() throws Exception {
        assertThat((String) send("<b>대찬</b>", EmailCodePurpose.PASSWORD_RESET).getContent())
                .contains("&lt;b&gt;대찬&lt;/b&gt;");
    }

    private static MimeMessage send(String academyName, EmailCodePurpose purpose) throws Exception {
        JavaMailSender sender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        given(sender.createMimeMessage()).willReturn(message);

        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        new SmtpEmailCodeMailAdapter(sender, engine, "no-reply@localhost")
                .send(new EmailCodeMail("hong@example.com", academyName, purpose, "731058"));

        verify(sender).send(message);
        return message;
    }
}

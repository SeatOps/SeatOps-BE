package deachanPJ.deachan.domain.auth.domain.repository;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodeMail;
import deachanPJ.deachan.global.security.NotTenantScoped;

public interface EmailCodeMailPort {

    @NotTenantScoped(reason = "조회가 아닌 메일 발송")
    void send(EmailCodeMail mail);
}

package deachanPJ.deachan.domain.user.domain.repository;

import deachanPJ.deachan.domain.user.domain.model.InvitationMail;
import deachanPJ.deachan.global.security.NotTenantScoped;

public interface InvitationMailPort {

    @NotTenantScoped(reason = "조회가 아닌 메일 발송")
    void send(InvitationMail mail);
}

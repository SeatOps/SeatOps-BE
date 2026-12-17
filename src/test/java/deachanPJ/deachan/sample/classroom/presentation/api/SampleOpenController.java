package deachanPJ.deachan.sample.classroom.presentation.api;

import deachanPJ.deachan.global.security.PermitAllEndpoint;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 공개 API 예시. 주소가 SecurityConfig의 공개 목록(/api/auth/**)에 있고 @PermitAllEndpoint가 붙어 있다. */
@RestController
public class SampleOpenController {

    @PostMapping("/api/auth/sample-open")
    @PermitAllEndpoint
    public String open() {
        return "ok";
    }
}

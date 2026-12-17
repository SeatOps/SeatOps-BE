package deachanPJ.deachan.sample.classroom.presentation.api;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 슈퍼어드민 전용 API 예시. 학원을 전환한 동안에는 부를 수 없다. */
@RestController
public class SampleSuperAdminController {

    @GetMapping("/api/sample-academies")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public String academies() {
        return "ok";
    }
}

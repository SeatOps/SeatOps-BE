package deachanPJ.deachan.architecture.violation;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** 규칙이 실제로 실패하는지 보려고 일부러 틀리게 만든 예. 빈으로 등록되지 않게 @RestController는 붙이지 않는다. */
public interface ViolatingController {

    @GetMapping("/violation")
    void withoutPreAuthorize();

    @PostMapping("/violation")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    void postWithoutAudited();

    @PutMapping("/violation")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    void putWithoutAudited();

    @PatchMapping("/violation")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    void patchWithoutAudited();

    @DeleteMapping("/violation")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    void deleteWithoutAudited();

    @RequestMapping("/violation/any")
    @PreAuthorize("hasRole('ACADEMY_ADMIN')")
    void anyMethodWithoutAudited();
}

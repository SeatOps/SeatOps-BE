package deachanPJ.deachan.domain.academy.domain.repository;

import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.domain.model.AcademySummary;
import deachanPJ.deachan.global.security.NotTenantScoped;

import java.util.List;
import java.util.Optional;

public interface AcademyRepository {

    Optional<Academy> findById(Long academyId);

    Academy save(Academy academy);

    @NotTenantScoped(reason = "학원 이름은 서비스 전체에서 중복을 확인")
    boolean existsByName(String name);

    @NotTenantScoped(reason = "슈퍼어드민이 전체 학원 목록을 본다")
    List<AcademySummary> findSummaries(AcademySort sort);
}

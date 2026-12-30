package deachanPJ.deachan.domain.academy.application.usecase;

import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.domain.model.AcademySummary;

import java.util.List;

public interface AcademyUseCase {

    Academy register(String name);

    List<AcademySummary> findAll(AcademySort sort);

    /** 없으면 ACADEMY_NOT_FOUND */
    Academy get(Long academyId);
}

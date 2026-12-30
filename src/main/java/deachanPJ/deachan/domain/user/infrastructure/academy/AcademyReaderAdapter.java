package deachanPJ.deachan.domain.user.infrastructure.academy;

import deachanPJ.deachan.domain.academy.application.usecase.AcademyUseCase;
import deachanPJ.deachan.domain.user.domain.repository.AcademyReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AcademyReaderAdapter implements AcademyReader {

    private final AcademyUseCase academyUseCase;

    @Override
    public String getName(Long academyId) {
        return academyUseCase.get(academyId).name();
    }
}

# 헥사고날 도메인 뼈대 코드 (SeatOps)

`{name}` = 패키지(소문자), `{Aggregate}` = 애그리거트(PascalCase), `{aggregate}` = camelCase, `{AGGREGATE}` = 대문자 스네이크, `{table_name}` = 테이블명(TODO — 마이그레이션 승인 후 확정).
루트 패키지: `deachanPJ.deachan.domain.{name}`. 아래 코드는 **필드 없는 빈 뼈대**다. 업무 필드·검증·상태는 지어내지 않고 `TODO`로 둔다.

## 계층과 책임

```text
presentation.api            → HTTP 진입점. UseCase 인터페이스에만 의존
application.usecase         → 인바운드 포트(UseCase 인터페이스) + Command
application.service         → UseCase 구현. 트랜잭션 경계, 도메인 객체 조합
domain.model                → 순수 도메인. JPA 애노테이션 없음
domain.repository           → 이 애그리거트 저장용 아웃바운드 포트
domain.exception            → 도메인 실패 코드(ErrorCode enum)
infrastructure.persistence  → 포트 구현(Adapter) + JPA 엔티티 + MapStruct 매퍼 + Spring Data
```

- Service는 JPA를 모른다. `{Aggregate}Repository`(포트)만 안다.
- 공통 약속의 이유와 예시는 `docs/tenant-guide.md`에 있다.
- 도메인 모델과 JPA 엔티티는 항상 분리한다. 매퍼가 둘을 오간다.
- 도메인 생성자는 private. 신규는 `create`, DB 복원은 `reconstruct`.
- `toEntity`는 MapStruct가 생성한다(JpaEntity의 Lombok `@Builder` 사용 — `lombok-mapstruct-binding` 필요). `toDomain`은 private 생성자·팩토리를 거쳐야 해서 `default` 메서드로 `reconstruct`를 호출한다.

## 코드

### presentation/api/{Aggregate}Controller.java
```java
package deachanPJ.deachan.domain.{name}.presentation.api;

import deachanPJ.deachan.domain.{name}.application.usecase.Create{Aggregate}Command;
import deachanPJ.deachan.domain.{name}.application.usecase.{Aggregate}CommandUseCase;
import deachanPJ.deachan.domain.{name}.presentation.api.request.Create{Aggregate}Request;
import deachanPJ.deachan.domain.{name}.presentation.api.response.{Aggregate}Response;
import deachanPJ.deachan.global.audit.Audited;
import deachanPJ.deachan.global.security.CurrentUser;
import deachanPJ.deachan.global.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
// TODO: URL은 API 명세로 확정(승인 영역)
@RequestMapping("/api/{name}")
@RequiredArgsConstructor
public class {Aggregate}Controller {

    // 구현 클래스가 아니라 인터페이스에만 의존한다
    private final {Aggregate}CommandUseCase {aggregate}CommandUseCase;

    @PostMapping
    @PreAuthorize("hasRole('ACADEMY_ADMIN')") // TODO: API 명세의 사용 계층대로
    @Audited(action = "{AGGREGATE}_CREATE", targetType = "{AGGREGATE}", target = "#result.id")
    public ResponseEntity<{Aggregate}Response> create{Aggregate}(
            @CurrentUser LoginUser user,
            @Valid @RequestBody Create{Aggregate}Request request
    ) {
        Long id = {aggregate}CommandUseCase.create{Aggregate}(new Create{Aggregate}Command(
                user.academyId()
                // TODO: request 필드를 Command로 옮긴다
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(new {Aggregate}Response(id));
    }
}
```

### presentation/api/request/Create{Aggregate}Request.java
```java
package deachanPJ.deachan.domain.{name}.presentation.api.request;

// TODO: API 명세의 요청 필드로 교체 (검증 애노테이션 포함)
public record Create{Aggregate}Request() {
}
```

### presentation/api/response/{Aggregate}Response.java
```java
package deachanPJ.deachan.domain.{name}.presentation.api.response;

// TODO: API 명세의 응답 필드로 교체
public record {Aggregate}Response(Long id) {
}
```

### application/usecase/Create{Aggregate}Command.java, {Aggregate}CommandUseCase.java
```java
package deachanPJ.deachan.domain.{name}.application.usecase;

// TODO: 업무 필드 추가
public record Create{Aggregate}Command(Long academyId) {
}
```
```java
package deachanPJ.deachan.domain.{name}.application.usecase;

public interface {Aggregate}CommandUseCase {
    Long create{Aggregate}(Create{Aggregate}Command command);
}
```

### application/service/{Aggregate}CommandService.java
```java
package deachanPJ.deachan.domain.{name}.application.service;

import deachanPJ.deachan.domain.{name}.application.usecase.Create{Aggregate}Command;
import deachanPJ.deachan.domain.{name}.application.usecase.{Aggregate}CommandUseCase;
import deachanPJ.deachan.domain.{name}.domain.model.{Aggregate};
import deachanPJ.deachan.domain.{name}.domain.repository.{Aggregate}Repository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class {Aggregate}CommandService implements {Aggregate}CommandUseCase {

    // JPA를 모른다 — 도메인 포트에만 의존
    private final {Aggregate}Repository {aggregate}Repository;

    @Override
    public Long create{Aggregate}(Create{Aggregate}Command command) {
        // TODO: 권한·중복 등 업무 검증. 시간 규칙이 있으면 Clock을 주입받아 쓴다(테스트에서 고정)
        {Aggregate} {aggregate} = {Aggregate}.create(command.academyId());

        {Aggregate} saved = {aggregate}Repository.save({aggregate});

        log.info("event={aggregate}_created {aggregate}Id={}", saved.getId());
        return saved.getId();
    }
}
```

### domain/model/{Aggregate}.java
```java
package deachanPJ.deachan.domain.{name}.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class {Aggregate} {

    private final Long id;
    private final Long academyId;
    // TODO: 업무 필드. 상태 변경은 세터가 아니라 의미 있는 도메인 메서드로, 그 안에서 불변식을 검증한다

    // DB 복원용
    public static {Aggregate} reconstruct(Long id, Long academyId) {
        return new {Aggregate}(id, academyId);
    }

    // 신규 생성용 (ID 없음)
    public static {Aggregate} create(Long academyId) {
        return new {Aggregate}(null, academyId);
    }
}
```

### domain/repository/{Aggregate}Repository.java
```java
package deachanPJ.deachan.domain.{name}.domain.repository;

import deachanPJ.deachan.domain.{name}.domain.model.{Aggregate};

import java.util.Optional;

public interface {Aggregate}Repository {
    // save 말고는 모두 academyId를 받는다 (ArchitectureTest가 검사)
    Optional<{Aggregate}> findById(Long academyId, Long {aggregate}Id);

    {Aggregate} save({Aggregate} {aggregate});
    // TODO: 필요한 조회 메서드만 추가 (처음엔 최소한)
}
```

### domain/exception/{Aggregate}ErrorCode.java
```java
package deachanPJ.deachan.domain.{name}.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

// 던질 때: new NotFoundException({Aggregate}ErrorCode.{AGGREGATE}_NOT_FOUND). 다른 학원 것도 같은 404다
@Getter
@RequiredArgsConstructor
public enum {Aggregate}ErrorCode implements ErrorCode {
    {AGGREGATE}_NOT_FOUND(HttpStatus.NOT_FOUND, "{한글명}을(를) 찾을 수 없습니다");
    // TODO: API 명세의 실패 코드 추가

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }
}
```

### infrastructure/persistence/{Aggregate}JpaEntity.java
```java
package deachanPJ.deachan.domain.{name}.infrastructure.persistence;

import deachanPJ.deachan.domain.{name}.domain.model.{Aggregate};
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
// TODO: 테이블명 확정. 모든 환경이 ddl-auto: validate → Flyway 마이그레이션(승인 영역) 없이는 앱이 뜨지 않는다
@Table(name = "{table_name}")
public class {Aggregate}JpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 컬럼 이름이 자동으로 스네이크 표기가 되지 않으므로 name을 적는다
    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    // TODO: 컬럼 (생성일 등 공통 컬럼용 베이스 엔티티는 아직 없다)

    // MapStruct가 이 빌더로 toEntity를 생성한다
    @Builder
    private {Aggregate}JpaEntity(Long id, Long academyId) {
        this.id = id;
        this.academyId = academyId;
    }

    // 이미 있는 행을 도메인 값으로 갱신
    public void updateFromDomain({Aggregate} {aggregate}) {
        // TODO: 변경 가능한 필드 복사
    }
}
```

### infrastructure/persistence/{Aggregate}PersistenceMapper.java
```java
package deachanPJ.deachan.domain.{name}.infrastructure.persistence;

import deachanPJ.deachan.domain.{name}.domain.model.{Aggregate};
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

// 필드를 추가하고 매퍼를 안 고치면 컴파일 오류로 잡힌다 (unmappedTargetPolicy = ERROR)
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface {Aggregate}PersistenceMapper {

    // MapStruct 생성 (JpaEntity의 @Builder 사용)
    {Aggregate}JpaEntity toEntity({Aggregate} {aggregate});

    // 도메인은 private 생성자 + reconstruct 팩토리라 MapStruct가 못 만든다 → 직접 호출
    default {Aggregate} toDomain({Aggregate}JpaEntity entity) {
        return {Aggregate}.reconstruct(
                entity.getId(),
                entity.getAcademyId()
                // TODO: 필드 추가 시 함께 넘긴다
        );
    }
}
```

### infrastructure/persistence/SpringData{Aggregate}Repository.java
```java
package deachanPJ.deachan.domain.{name}.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SpringData{Aggregate}Repository extends JpaRepository<{Aggregate}JpaEntity, Long> {

    Optional<{Aggregate}JpaEntity> findByIdAndAcademyId(Long id, Long academyId);

    // TODO: 필요한 쿼리 메서드만 추가. 직접 쓴 쿼리·락은 리포지토리 테스트(MySQL) 대상
}
```

### infrastructure/persistence/{Aggregate}RepositoryAdapter.java
```java
package deachanPJ.deachan.domain.{name}.infrastructure.persistence;

import deachanPJ.deachan.domain.{name}.domain.exception.{Aggregate}ErrorCode;
import deachanPJ.deachan.domain.{name}.domain.model.{Aggregate};
import deachanPJ.deachan.domain.{name}.domain.repository.{Aggregate}Repository;
import deachanPJ.deachan.global.error.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
@Transactional
@RequiredArgsConstructor
public class {Aggregate}RepositoryAdapter implements {Aggregate}Repository {

    private final SpringData{Aggregate}Repository springData{Aggregate}Repository;
    private final {Aggregate}PersistenceMapper {aggregate}PersistenceMapper;

    @Override
    @Transactional(readOnly = true)
    public Optional<{Aggregate}> findById(Long academyId, Long {aggregate}Id) {
        return springData{Aggregate}Repository.findByIdAndAcademyId({aggregate}Id, academyId)
                .map({aggregate}PersistenceMapper::toDomain);
    }

    @Override
    public {Aggregate} save({Aggregate} {aggregate}) {
        // ID가 있으면 조회 후 필드만 갱신, 없으면 새로 저장
        if ({aggregate}.getId() != null) {
            {Aggregate}JpaEntity existing = springData{Aggregate}Repository
                    .findByIdAndAcademyId({aggregate}.getId(), {aggregate}.getAcademyId())
                    .orElseThrow(() -> new NotFoundException({Aggregate}ErrorCode.{AGGREGATE}_NOT_FOUND));
            existing.updateFromDomain({aggregate});
            return {aggregate}PersistenceMapper.toDomain(existing);
        }
        {Aggregate}JpaEntity saved = springData{Aggregate}Repository.save({aggregate}PersistenceMapper.toEntity({aggregate}));
        return {aggregate}PersistenceMapper.toDomain(saved);
    }
}
```

### 서비스 단위 테스트 — src/test/java/deachanPJ/deachan/domain/{name}/application/service/{Aggregate}CommandServiceTest.java
Spring 없이, 포트는 mock. 업무 규칙이 생기면 규칙마다 테스트를 추가한다.
```java
package deachanPJ.deachan.domain.{name}.application.service;

import deachanPJ.deachan.domain.{name}.application.usecase.Create{Aggregate}Command;
import deachanPJ.deachan.domain.{name}.domain.model.{Aggregate};
import deachanPJ.deachan.domain.{name}.domain.repository.{Aggregate}Repository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class {Aggregate}CommandServiceTest {

    @Mock
    private {Aggregate}Repository {aggregate}Repository;

    @InjectMocks
    private {Aggregate}CommandService {aggregate}CommandService;

    @Test
    void 생성하면_저장하고_ID를_반환한다() {
        given({aggregate}Repository.save(any({Aggregate}.class))).willReturn({Aggregate}.reconstruct(1L, 7L));

        Long id = {aggregate}CommandService.create{Aggregate}(new Create{Aggregate}Command(7L));

        assertThat(id).isEqualTo(1L);
        verify({aggregate}Repository).save(any({Aggregate}.class));
        // TODO: 업무 규칙(검증 실패, 권한, 시간 규칙 등)별 테스트 추가
    }
}
```

## 일부러 안 넣은 것

- 공통 `ResponseCode`/`GlobalApiResponse`/`CreatedAtEntity`/`MapStructConfig`: 저장소에 없다. 필요하면 팀에 제안하고 따로 만든다.
- Flyway 마이그레이션, `SecurityConfig` 공개 주소 추가: 승인 영역.
- 다른 도메인 연동 포트, 조회(Query) UseCase, 스케줄러: 필요할 때 사람과 정한 뒤 별도로 설계. 조회는 Command와 같은 UseCase에 섞지 않는다.

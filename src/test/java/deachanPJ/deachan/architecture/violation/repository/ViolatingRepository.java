package deachanPJ.deachan.architecture.violation.repository;

import deachanPJ.deachan.global.security.NotTenantScoped;

import java.util.List;

/** 규칙이 실제로 실패하는지 보려고 일부러 틀리게 만든 예. */
public interface ViolatingRepository {

    List<String> findAllWithoutAcademy();

    void deleteById(Long classroomId);

    @NotTenantScoped(reason = "아이디는 서비스 전체에서 유일하다")
    String findByUsername(String username);

    void save(String classroom);
}

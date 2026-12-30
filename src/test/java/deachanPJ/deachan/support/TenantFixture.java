package deachanPJ.deachan.support;

import org.springframework.jdbc.core.JdbcTemplate;

/** 통합 테스트용 학원·사용자·강의실 데이터. 컨텍스트와 DB를 공유하므로 테스트가 끝나면 deleteAll로 지운다. */
public class TenantFixture {

    private final JdbcTemplate jdbcTemplate;

    public TenantFixture(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insertAcademy(long id, String status) {
        jdbcTemplate.update("INSERT INTO academy (academy_id, name, status, created_at, updated_at) VALUES (?, ?, ?, NOW(6), NOW(6))",
                id, "학원" + id, status);
    }

    public void insertUser(long id, Long academyId, String role, String status) {
        jdbcTemplate.update("""
                INSERT INTO users (user_id, academy_id, role, status, username, password, name, email, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'hash', '테스트', ?, NOW(6), NOW(6))
                """, id, academyId, role, status, "user" + id, "user" + id + "@example.com");
    }

    public void insertClassroom(long id, long academyId, String name) {
        jdbcTemplate.update("INSERT INTO classroom (classroom_id, academy_id, name, created_at, updated_at) VALUES (?, ?, ?, NOW(6), NOW(6))",
                id, academyId, name);
    }

    public String classroomName(long id) {
        return jdbcTemplate.queryForObject("SELECT name FROM classroom WHERE classroom_id = ?", String.class, id);
    }

    public void deleteAll() {
        for (String table : new String[]{"audit_log", "admin_invitation",
                "course", "instructor", "subject",
                "seat", "template_version", "seat_template", "classroom", "users", "academy"}) {
            jdbcTemplate.update("DELETE FROM " + table);
        }
    }
}

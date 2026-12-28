package deachanPJ.deachan.migration;

import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ErdV3MigrationTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	@DisplayName("V1 → V3 적용 후 레거시 테이블은 없고 ERD v3 테이블 19개만 남는다")
	void migratesToErdV3() {
		List<String> versions = jdbcTemplate.queryForList(
				"SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank", String.class);
		List<String> tables = jdbcTemplate.queryForList(
				"SELECT table_name FROM information_schema.tables"
						+ " WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'", String.class);

		assertThat(versions).startsWith("1", "2", "3");
		assertThat(tables)
				.doesNotContain("user", "jwt_refresh_entity", "lecture")
				.containsExactlyInAnyOrder(
						"academy", "users", "admin_invitation", "student", "user_consent",
						"subject", "instructor", "course", "enrollment",
						"classroom", "seat_template", "template_version", "seat",
						"repeat_group", "course_session", "blocked_seat", "reservation",
						"banner", "audit_log");
	}

	@Test
	@DisplayName("PK는 {테이블}_id 이고 옛 컬럼 이름은 남지 않는다")
	void renamesColumns() {
		List<String> primaryKeys = jdbcTemplate.queryForList(
				"SELECT CONCAT(table_name, '.', column_name) FROM information_schema.key_column_usage"
						+ " WHERE table_schema = DATABASE() AND constraint_name = 'PRIMARY'"
						+ " AND table_name NOT IN ('flyway_schema_history', 'student')", String.class);
		List<String> oldColumns = jdbcTemplate.queryForList(
				"SELECT CONCAT(table_name, '.', column_name) FROM information_schema.columns"
						+ " WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'"
						+ " AND column_name IN ('id', 'login_id', 'password_hash', 'name_active',"
						+ " 'active_template_id', 'version_id', 'template_id', 'session_id')", String.class);

		assertThat(primaryKeys).hasSize(18).allSatisfy(key -> {
			String[] parts = key.split("\\.");
			assertThat(parts[1]).isEqualTo(parts[0].equals("users") ? "user_id" : parts[0] + "_id");
		});
		assertThat(oldColumns).isEmpty();
	}

	@Test
	@DisplayName("이름은 삭제 안 된 것끼리만 겹칠 수 없고 강의실의 기본 템플릿은 하나뿐이다")
	void keepsUniqueRulesAmongActiveRows() {
		TenantFixture fixture = new TenantFixture(jdbcTemplate);
		fixture.deleteAll();
		fixture.insertAcademy(1L, "ACTIVE");
		fixture.insertClassroom(1L, 1L, "A");

		assertThatThrownBy(() -> fixture.insertClassroom(2L, 1L, "A")).isInstanceOf(DuplicateKeyException.class);
		insertTemplate(1L, "기본", true);
		assertThatThrownBy(() -> insertTemplate(2L, "시험", true)).isInstanceOf(DuplicateKeyException.class);
		insertTemplate(3L, "시험", false);
		insertTemplate(4L, "자습", false);

		jdbcTemplate.update("UPDATE seat_template SET deleted_at = NOW(6) WHERE seat_template_id = 1");
		insertTemplate(5L, "기본", true);

		jdbcTemplate.update("DELETE FROM seat_template");
		fixture.deleteAll();
	}

	private void insertTemplate(long id, String name, boolean isDefault) {
		jdbcTemplate.update("INSERT INTO seat_template (seat_template_id, academy_id, classroom_id, name, is_default,"
				+ " created_at, updated_at) VALUES (?, 1, 1, ?, ?, NOW(6), NOW(6))", id, name, isDefault);
	}
}

package deachanPJ.deachan.migration;

import deachanPJ.deachan.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ErdV3MigrationTest extends IntegrationTestSupport {

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	@DisplayName("V1 → V2 적용 후 레거시 테이블은 없고 ERD v3 테이블 19개만 남는다")
	void migratesToErdV3() {
		List<String> versions = jdbcTemplate.queryForList(
				"SELECT version FROM flyway_schema_history WHERE success = 1 ORDER BY installed_rank", String.class);
		List<String> tables = jdbcTemplate.queryForList(
				"SELECT table_name FROM information_schema.tables"
						+ " WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'", String.class);

		assertThat(versions).startsWith("1", "2");
		assertThat(tables)
				.doesNotContain("user", "jwt_refresh_entity", "lecture")
				.containsExactlyInAnyOrder(
						"academy", "users", "admin_invitation", "student", "user_consent",
						"subject", "instructor", "course", "enrollment",
						"classroom", "seat_template", "template_version", "seat",
						"repeat_group", "course_session", "blocked_seat", "reservation",
						"banner", "audit_log");
	}
}

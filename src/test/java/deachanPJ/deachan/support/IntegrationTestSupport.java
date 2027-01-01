package deachanPJ.deachan.support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.mysql.MySQLContainer;

/**
 * 모든 통합 테스트의 부모. MySQL·Redis 컨테이너를 JVM에서 한 번만 띄우고 Spring 컨텍스트를 공유한다.
 * 하위 클래스에 @MockitoBean, @TestPropertySource 등을 붙이면 컨텍스트가 새로 만들어지니 피한다.
 * 컨테이너는 테스트 JVM이 끝나면 Testcontainers(Ryuk)가 정리한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {

	@ServiceConnection
	static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0");

	@ServiceConnection(name = "redis")
	static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

	static {
		Startables.deepStart(MYSQL, REDIS).join();
	}

	/**
	 * 이 테이블의 행 잠금을 기다리는 트랜잭션이 생길 때까지 최대 timeoutMillis 동안 확인한다.
	 * 잠금 대기 목록(performance_schema)은 테스트 계정에 권한이 없어 root로 읽는다.
	 */
	protected static boolean awaitRowLockWait(String table, long timeoutMillis) {
		long deadline = System.nanoTime() + timeoutMillis * 1_000_000;
		try (Connection connection = DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword());
			 PreparedStatement statement = connection.prepareStatement("""
					 SELECT COUNT(*) FROM performance_schema.data_lock_waits w
					 JOIN performance_schema.data_locks l ON l.ENGINE_LOCK_ID = w.REQUESTING_ENGINE_LOCK_ID
					 WHERE l.OBJECT_SCHEMA = DATABASE() AND l.OBJECT_NAME = ?
					 """)) {
			statement.setString(1, table);
			while (System.nanoTime() < deadline) {
				try (ResultSet result = statement.executeQuery()) {
					if (result.next() && result.getInt(1) > 0) {
						return true;
					}
				}
				Thread.sleep(20);
			}
			return false;
		} catch (SQLException e) {
			throw new IllegalStateException(e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}
}

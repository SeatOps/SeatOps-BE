package deachanPJ.deachan.support;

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
}

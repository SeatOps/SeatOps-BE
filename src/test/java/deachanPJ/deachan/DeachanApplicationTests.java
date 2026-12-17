package deachanPJ.deachan;

import deachanPJ.deachan.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DeachanApplicationTests extends IntegrationTestSupport {

	@Autowired
	MockMvc mockMvc;

	@Test
	void contextLoads() {
	}

	@Test
	@DisplayName("로그인 없이 헬스체크가 열리고 DB·Redis 연결이 정상이다")
	void healthIsUpWithoutLogin() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	@DisplayName("헬스체크는 GET만 로그인 없이 열린다")
	void healthOpensOnlyGet() throws Exception {
		mockMvc.perform(post("/actuator/health"))
				.andExpect(status().isUnauthorized());
	}

}

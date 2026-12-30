package deachanPJ.deachan.global.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** 운영에서 API 문서가 열리면 전체 API 주소·요청 형식이 드러난다. prod 설정에서 꺼져 있는지 본다. */
class OpenApiProdDisabledTest {

    @Test
    @DisplayName("prod 프로필은 문서 JSON과 Swagger 화면을 모두 끈다")
    void prodDisablesDocs() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application-prod.yml"));
        Properties prod = yaml.getObject();

        assertThat(prod.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
        assertThat(prod.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
    }
}

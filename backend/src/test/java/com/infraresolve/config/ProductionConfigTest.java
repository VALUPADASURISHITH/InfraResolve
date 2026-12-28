package com.infraresolve.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.infraresolve.service.FileStorageService;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

class ProductionConfigTest {

    @Test
    void productionPropertiesRequireExplicitDatabaseAndUploadEnvVarsAndSecureDefaults() throws Exception {
        Properties prod = PropertiesLoaderUtils.loadProperties(
                new ClassPathResource("application-prod.properties")
        );

        // Required environment variables must not have hardcoded local or credential fallbacks
        assertThat(prod.getProperty("spring.datasource.url")).isEqualTo("${DB_URL}");
        assertThat(prod.getProperty("spring.datasource.username")).isEqualTo("${DB_USERNAME}");
        assertThat(prod.getProperty("spring.datasource.password")).isEqualTo("${DB_PASSWORD}");
        assertThat(prod.getProperty("app.upload.dir")).isEqualTo("${UPLOAD_DIR}");

        // Schema and JPA safety
        assertThat(prod.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(prod.getProperty("spring.jpa.open-in-view")).isEqualTo("false");
        assertThat(prod.getProperty("spring.jpa.properties.hibernate.jdbc.time_zone")).isEqualTo("UTC");
        assertThat(prod.getProperty("spring.sql.init.mode")).isEqualTo("never");

        // Cookie, proxy, bootstrap, and scheduler defaults
        assertThat(prod.getProperty("server.servlet.session.cookie.http-only")).isEqualTo("true");
        assertThat(prod.getProperty("server.servlet.session.cookie.same-site")).isEqualTo("lax");
        assertThat(prod.getProperty("server.servlet.session.cookie.secure"))
                .isEqualTo("${SESSION_COOKIE_SECURE:true}");
        assertThat(prod.getProperty("server.forward-headers-strategy"))
                .isEqualTo("${FORWARD_HEADERS_STRATEGY:none}");
        assertThat(prod.getProperty("app.admin-bootstrap.enabled"))
                .isEqualTo("${ADMIN_BOOTSTRAP_ENABLED:false}");
        assertThat(prod.getProperty("app.escalation.enabled"))
                .isEqualTo("${ESCALATION_ENABLED:true}");
        assertThat(prod.getProperty("app.escalation.interval-ms"))
                .isEqualTo("${ESCALATION_INTERVAL_MS:300000}");
    }

    @Test
    void fileStorageServiceRejectsBlankUploadDirectory() {
        assertThatThrownBy(() -> new FileStorageService("   "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Upload directory configuration must not be empty");
    }
}

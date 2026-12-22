package com.carmart;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

class SmokeIT extends IntegrationTest {

    @Autowired TestRestTemplate http;

    @Test
    void readinessIsUpWithAllDependencies() {
        assertThat(http.getForObject("/actuator/health/readiness", String.class)).contains("\"UP\"");
    }

    @Test
    void openApiIsPublished() {
        assertThat(http.getForObject("/api/docs", String.class)).contains("\"openapi\"");
    }
}

package com.carmart;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.elasticsearch.ElasticsearchContainer;

/**
 * Base for integration tests: one set of real containers shared by every test class (singleton pattern),
 * so the Spring context is cached and containers start once per JVM.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "app.seed=false")
public abstract class IntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @ServiceConnection
    static final ElasticsearchContainer ELASTIC =
            new ElasticsearchContainer("docker.elastic.co/elasticsearch/elasticsearch:8.18.8")
                    .withEnv("xpack.security.enabled", "false")
                    .withEnv("ES_JAVA_OPTS", "-Xms256m -Xmx256m");

    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static final GenericContainer<?> OBJECT_STORE = new GenericContainer<>("chrislusf/seaweedfs:4.03")
            .withEnv("WEED_FIPS_MODE", "off")
            .withCreateContainerCmdModifier(c -> c.withEntrypoint("sh", "-c"))
            .withCommand(new String[] {"printf '{\"identities\":[{\"name\":\"app\",\"credentials\":[{\"accessKey\":\"test\",\"secretKey\":\"testsecret\"}],"
                    + "\"actions\":[\"Admin\",\"Read\",\"Write\",\"List\",\"Tagging\"]},{\"name\":\"anonymous\",\"actions\":[\"Read:listing-photos\"]}]}'"
                    + " > /tmp/s3.json && exec /entrypoint.sh server -dir=/data -s3 -s3.port=8333 -s3.config=/tmp/s3.json"})
            .withExposedPorts(8333)
            .waitingFor(Wait.forHttp("/healthz").forPort(8333));

    static {
        POSTGRES.start();
        ELASTIC.start();
        REDIS.start();
        OBJECT_STORE.start();
    }

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry r) {
        r.add("app.storage.endpoint", () -> "http://" + OBJECT_STORE.getHost() + ":" + OBJECT_STORE.getMappedPort(8333));
        r.add("app.storage.access-key", () -> "test");
        r.add("app.storage.secret-key", () -> "testsecret");
    }
}

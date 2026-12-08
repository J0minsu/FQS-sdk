package com.f4.fqs.springSdk.config;

import com.f4.fqs.springSdk.exception.FQSException;
import com.f4.fqs.springSdk.sdk.FQSSdkImpl;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static com.f4.fqs.springSdk.config.FakeFqsServer.empty;
import static com.f4.fqs.springSdk.config.FakeFqsServer.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FQSSdkConfigTest {

    private static FQSSdkProperties properties(String serverUrl) {
        FQSSdkProperties properties = new FQSSdkProperties();
        properties.setServerUrl(serverUrl);
        properties.setSecretKey("key-a");
        properties.setQueueName("queue-a");
        properties.setConnectTimeout(Duration.ofMillis(500));
        properties.setRequestTimeout(Duration.ofMillis(500));
        return properties;
    }

    @Test
    void server_url_설정으로_요청을_보낸다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":true}"))
                .on("/queue-a/queue/add", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":\"uuid-1\"}"))) {

            assertThat(new FQSSdkImpl(new FQSSdkConfig(properties(server.url() + "/"))).enqueue()).isEqualTo("uuid-1");
            assertThat(server.requests).extracting(FakeFqsServer.Recorded::path)
                    .containsExactly("/api/queue/validate", "/queue-a/queue/add");
        }
    }

    @Test
    void 검증_결과가_false_면_빈_생성이_실패한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":false}"))) {

            assertThatThrownBy(() -> new FQSSdkConfig(properties(server.url())))
                    .isInstanceOf(FQSException.class)
                    .hasMessageContaining("Invalid secretKey or queueName");
        }
    }

    @Test
    void 본문_없는_401을_상태_코드와_함께_던진다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":true}"))
                .on("/queue-a/queue/ranks", ex -> empty(ex, 401))) {

            FQSSdkImpl sdk = new FQSSdkImpl(new FQSSdkConfig(properties(server.url())));

            assertThatThrownBy(() -> sdk.retrieveQueueRank(UUID.randomUUID()))
                    .isInstanceOfSatisfying(FQSException.class, e -> assertThat(e.getStatusCode()).isEqualTo(401));
        }
    }

    @Test
    void 응답이_늦으면_타임아웃으로_끊는다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> {
                    Thread.sleep(3_000);
                    json(ex, 200, "{\"success\":\"true\",\"data\":true}");
                })) {

            long start = System.nanoTime();
            assertThatThrownBy(() -> new FQSSdkConfig(properties(server.url())))
                    .isInstanceOf(FQSException.class)
                    .hasMessageContaining("timeout");
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
        }
    }
}

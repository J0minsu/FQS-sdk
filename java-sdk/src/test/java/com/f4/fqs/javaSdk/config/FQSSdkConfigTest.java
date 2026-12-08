package com.f4.fqs.javaSdk.config;

import com.f4.fqs.javaSdk.exception.FQSException;
import com.f4.fqs.javaSdk.sdk.FQSSdkImpl;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static com.f4.fqs.javaSdk.config.FakeFqsServer.empty;
import static com.f4.fqs.javaSdk.config.FakeFqsServer.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FQSSdkConfigTest {

    private static final Duration SHORT = Duration.ofMillis(500);

    private static FQSSdkConfig config(FakeFqsServer server) {
        return new FQSSdkConfig(server.url(), "key-a", "queue-a", SHORT, SHORT);
    }

    @Test
    void 지정한_서버_주소로_검증하고_요청을_보낸다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":true}"))
                .on("/queue-a/queue/add", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":\"uuid-1\"}"))) {

            String id = new FQSSdkImpl(config(server)).enqueue();

            assertThat(id).isEqualTo("uuid-1");
            assertThat(server.requests).extracting(FakeFqsServer.Recorded::path)
                    .containsExactly("/api/queue/validate", "/queue-a/queue/add");
            assertThat(server.requests).allMatch(r -> "key-a".equals(r.secretKey()));
            assertThat(server.requests.get(0).query()).isEqualTo("queueName=queue-a");
        }
    }

    @Test
    void 검증_결과가_false_면_시작할_때_실패한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":false}"))) {

            assertThatThrownBy(() -> config(server))
                    .isInstanceOf(FQSException.class)
                    .hasMessageContaining("Invalid secretKey or queueName");
        }
    }

    @Test
    void 게이트웨이가_본문_없는_403을_주면_상태_코드와_원인을_담아_던진다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":true}"))
                .on("/queue-a/queue/ranks", ex -> empty(ex, 403))) {

            FQSSdkImpl sdk = new FQSSdkImpl(config(server));

            assertThatThrownBy(() -> sdk.retrieveQueueRank(UUID.randomUUID()))
                    .isInstanceOfSatisfying(FQSException.class, e -> {
                        assertThat(e.getStatusCode()).isEqualTo(403);
                        assertThat(e.getMessage()).contains("secret key is not valid");
                    });
        }
    }

    @Test
    void 서버_에러_응답의_코드와_메시지를_그대로_전달한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":true}"))
                .on("/queue-a/queue/ranks", ex -> json(ex, 400,
                        "{\"success\":\"false\",\"code\":\"QUEUE_001\",\"msg\":\"대기열에 존재하지 않는 사용자입니다\"}"))) {

            FQSSdkImpl sdk = new FQSSdkImpl(config(server));

            assertThatThrownBy(() -> sdk.retrieveQueueRank(UUID.randomUUID()))
                    .isInstanceOfSatisfying(FQSException.class, e -> {
                        assertThat(e.getStatusCode()).isEqualTo(400);
                        assertThat(e.getMessage()).contains("QUEUE_001");
                    });
        }
    }

    @Test
    void 응답이_늦으면_타임아웃으로_끊는다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/api/queue/validate", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":true}"))
                .on("/queue-a/queue/consume", ex -> {
                    Thread.sleep(3_000);
                    json(ex, 200, "{\"success\":\"true\",\"data\":[]}");
                })) {

            FQSSdkImpl sdk = new FQSSdkImpl(config(server));
            long start = System.nanoTime();

            assertThatThrownBy(() -> sdk.dequeue(1))
                    .isInstanceOf(FQSException.class)
                    .hasMessageContaining("timeout");
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
        }
    }

    @Test
    void 서버_주소가_비어_있으면_바로_실패한다() {
        assertThatThrownBy(() -> new FQSSdkConfig(" ", "key-a", "queue-a", SHORT, SHORT))
                .isInstanceOf(FQSException.class)
                .hasMessageContaining("serverUrl");
    }
}

package com.f4.fqs.javaSdk.config;

import com.f4.fqs.javaSdk.exception.FQSAuthException;
import com.f4.fqs.javaSdk.exception.FQSException;
import com.f4.fqs.javaSdk.exception.FQSQueueClosedException;
import com.f4.fqs.javaSdk.exception.FQSRateLimitedException;
import com.f4.fqs.javaSdk.response.QueueRank;
import com.f4.fqs.javaSdk.sdk.FQSSdkImpl;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static com.f4.fqs.javaSdk.config.FakeFqsServer.empty;
import static com.f4.fqs.javaSdk.config.FakeFqsServer.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FQSSdkConfigTest {

    private static final Duration SHORT = Duration.ofMillis(500);
    private static final String NOT_IN_QUEUE =
            "{\"success\":\"false\",\"code\":\"QUEUE_001\",\"msg\":\"대기열에 존재하지 않는 사용자입니다\"}";

    private static FQSSdkConfig config(FakeFqsServer server) {
        return new FQSSdkConfig(server.url(), "key-a", 42L, SHORT, SHORT);
    }

    @Test
    void 시작할_때_없는_대기표로_순번을_물어_키를_확인하고_queueId_경로로_요청한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/add", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":\"uuid-1\"}"))) {

            String id = new FQSSdkImpl(config(server)).enqueue();

            assertThat(id).isEqualTo("uuid-1");
            assertThat(server.requests).extracting(FakeFqsServer.Recorded::path)
                    .containsExactly("/42/queue/ranks", "/42/queue/add");
            assertThat(server.requests).allMatch(r -> "key-a".equals(r.secretKey()));
            assertThat(server.requests.get(0).query()).startsWith("identifier=");
        }
    }

    @Test
    void 키가_틀리거나_닫힌_큐면_시작할_때_실패한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> empty(ex, 403))) {

            assertThatThrownBy(() -> config(server))
                    .isInstanceOfSatisfying(FQSException.class, e -> {
                        assertThat(e.getStatusCode()).isEqualTo(403);
                        assertThat(e.getMessage()).contains("Invalid secretKey or queueId");
                    });
        }
    }

    @Test
    void queueId는_양수여야_한다() {
        assertThatThrownBy(() -> new FQSSdkConfig("http://localhost:1", "key-a", 0L, SHORT, SHORT))
                .isInstanceOf(FQSException.class)
                .hasMessageContaining("queueId");
    }

    @Test
    void 쓰는_도중_큐가_닫혀_본문_없는_403이_오면_상태_코드와_원인을_담아_던진다() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> {
                    if (calls.getAndIncrement() == 0) {
                        json(ex, 400, NOT_IN_QUEUE); // 시작 확인은 통과
                    } else {
                        empty(ex, 403);              // 그 뒤 큐가 닫힘
                    }
                })) {

            FQSSdkImpl sdk = new FQSSdkImpl(config(server));

            assertThatThrownBy(() -> sdk.retrieveQueueRank(UUID.randomUUID()))
                    .isInstanceOfSatisfying(FQSAuthException.class, e -> {
                        assertThat(e.getStatusCode()).isEqualTo(403);
                        assertThat(e.getErrorCode()).isNull();
                        assertThat(e.getMessage()).contains("secret key is not valid");
                    });
        }
    }

    @Test
    void 서버_에러_응답의_코드와_메시지를_그대로_전달한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/consume", ex -> json(ex, 400,
                        "{\"success\":\"false\",\"code\":\"QUEUE_007\",\"msg\":\"한 번에 입장시킬 수 있는 인원을 넘었습니다\"}"))) {

            FQSSdkImpl sdk = new FQSSdkImpl(config(server));

            assertThatThrownBy(() -> sdk.dequeue(5000))
                    .isExactlyInstanceOf(FQSException.class)
                    .satisfies(e -> {
                        FQSException fe = (FQSException) e;
                        assertThat(fe.getStatusCode()).isEqualTo(400);
                        assertThat(fe.getErrorCode()).isEqualTo("QUEUE_007");
                        assertThat(fe.getMessage()).contains("QUEUE_007");
                    });
        }
    }

    @Test
    void 순번은_상태_객체로_받고_서버가_필드를_더해도_깨지지_않는다() throws Exception {
        UUID waiting = UUID.randomUUID();
        UUID admitted = UUID.randomUUID();
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> {
                    String q = ex.getRequestURI().getQuery();
                    if (q.contains(waiting.toString())) {
                        json(ex, 200, "{\"success\":\"true\",\"data\":{\"status\":\"WAITING\",\"rank\":250,\"pollAfterSeconds\":5,\"estimatedWaitSeconds\":40}}");
                    } else if (q.contains(admitted.toString())) {
                        json(ex, 200, "{\"success\":\"true\",\"data\":{\"status\":\"ADMITTED\",\"rank\":0,\"pollAfterSeconds\":0}}");
                    } else {
                        json(ex, 400, NOT_IN_QUEUE);
                    }
                })) {

            FQSSdkImpl sdk = new FQSSdkImpl(config(server));

            QueueRank w = sdk.retrieveQueueRank(waiting);
            assertThat(w.getStatus()).isEqualTo(QueueRank.Status.WAITING);
            assertThat(w.getRank()).isEqualTo(250L);
            assertThat(w.getPollAfterSeconds()).isEqualTo(5);
            assertThat(sdk.retrieveQueueRank(admitted).isAdmitted()).isTrue();
            assertThat(sdk.awaitAdmission(admitted, Duration.ofSeconds(1)).isAdmitted()).isTrue();
        }
    }

    @Test
    void 거절_사유별로_예외_타입이_나뉜다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/add", ex -> json(ex, 429,
                        "{\"success\":\"false\",\"code\":\"QUEUE_006\",\"msg\":\"대기열이 가득 찼습니다\"}"))
                .on("/42/queue/consume", ex -> json(ex, 409,
                        "{\"success\":\"false\",\"code\":\"QUEUE_008\",\"msg\":\"지금은 입장 처리를 할 수 없는 대기열입니다\"}"))) {

            FQSSdkImpl sdk = new FQSSdkImpl(config(server));

            assertThatThrownBy(sdk::enqueue).isInstanceOf(FQSRateLimitedException.class);
            assertThatThrownBy(() -> sdk.dequeue(1)).isInstanceOf(FQSQueueClosedException.class);
        }
    }

    @Test
    void dequeue에_size를_비우면_서버_기본값을_쓴다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/consume", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":[\"a\"]}"))) {

            List<String> admitted = new FQSSdkImpl(config(server)).dequeue(null);

            assertThat(admitted).containsExactly("a");
            assertThat(server.requests.get(1).query()).isNull();
        }
    }

    @Test
    void 응답이_늦으면_타임아웃으로_끊는다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/consume", ex -> {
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
        assertThatThrownBy(() -> new FQSSdkConfig(" ", "key-a", 42L, SHORT, SHORT))
                .isInstanceOf(FQSException.class)
                .hasMessageContaining("serverUrl");
    }
}

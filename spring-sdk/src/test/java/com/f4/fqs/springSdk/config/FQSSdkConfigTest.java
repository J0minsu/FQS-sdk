package com.f4.fqs.springSdk.config;

import com.f4.fqs.springSdk.exception.FQSAuthException;
import com.f4.fqs.springSdk.exception.FQSException;
import com.f4.fqs.springSdk.exception.FQSQueueClosedException;
import com.f4.fqs.springSdk.exception.FQSRateLimitedException;
import com.f4.fqs.springSdk.response.QueueRank;
import com.f4.fqs.springSdk.sdk.FQSSdkImpl;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static com.f4.fqs.springSdk.config.FakeFqsServer.empty;
import static com.f4.fqs.springSdk.config.FakeFqsServer.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FQSSdkConfigTest {

    private static final String NOT_IN_QUEUE =
            "{\"success\":\"false\",\"code\":\"QUEUE_001\",\"msg\":\"대기열에 존재하지 않는 사용자입니다\"}";

    private static FQSSdkProperties properties(String serverUrl) {
        FQSSdkProperties properties = new FQSSdkProperties();
        properties.setServerUrl(serverUrl);
        properties.setSecretKey("key-a");
        properties.setQueueId(42L);
        properties.setConnectTimeout(Duration.ofMillis(500));
        properties.setRequestTimeout(Duration.ofMillis(500));
        return properties;
    }

    @Test
    void server_url과_queueId로_시작_확인을_하고_요청을_보낸다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/add", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":\"uuid-1\"}"))) {

            assertThat(new FQSSdkImpl(new FQSSdkConfig(properties(server.url() + "/"))).enqueue()).isEqualTo("uuid-1");
            assertThat(server.requests).extracting(FakeFqsServer.Recorded::path)
                    .containsExactly("/42/queue/ranks", "/42/queue/add");
        }
    }

    @Test
    void 키가_틀리면_빈_생성이_실패한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> empty(ex, 403))) {

            assertThatThrownBy(() -> new FQSSdkConfig(properties(server.url())))
                    .isInstanceOf(FQSException.class)
                    .hasMessageContaining("Invalid secretKey or queueId");
        }
    }

    @Test
    void queue_id가_없으면_빈_생성이_실패한다() {
        FQSSdkProperties properties = properties("http://localhost:1");
        properties.setQueueId(null);

        assertThatThrownBy(() -> new FQSSdkConfig(properties))
                .isInstanceOf(FQSException.class)
                .hasMessageContaining("f4.fqs.queue-id");
    }

    @Test
    void 본문_없는_401을_상태_코드와_함께_던진다() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> {
                    if (calls.getAndIncrement() == 0) json(ex, 400, NOT_IN_QUEUE);
                    else empty(ex, 401);
                })) {

            FQSSdkImpl sdk = new FQSSdkImpl(new FQSSdkConfig(properties(server.url())));

            assertThatThrownBy(() -> sdk.retrieveQueueRank(UUID.randomUUID()))
                    .isInstanceOfSatisfying(FQSAuthException.class, e -> assertThat(e.getStatusCode()).isEqualTo(401));
        }
    }

    @Test
    void 순번은_상태_객체로_받는다() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> {
                    if (calls.getAndIncrement() == 0) json(ex, 400, NOT_IN_QUEUE);
                    else json(ex, 200, "{\"success\":\"true\",\"data\":{\"status\":\"WAITING\",\"rank\":1500,\"pollAfterSeconds\":10,\"estimatedWaitSeconds\":90}}");
                })) {

            FQSSdkImpl sdk = new FQSSdkImpl(new FQSSdkConfig(properties(server.url())));

            QueueRank rank = sdk.retrieveQueueRank(UUID.randomUUID());
            assertThat(rank.getStatus()).isEqualTo(QueueRank.Status.WAITING);
            assertThat(rank.getRank()).isEqualTo(1500L);
            assertThat(rank.getPollAfterSeconds()).isEqualTo(10);
        }
    }

    @Test
    void 닫힌_큐와_가득_찬_큐는_예외_타입으로_구분한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/add", ex -> json(ex, 409, "{\"success\":\"false\",\"code\":\"QUEUE_005\",\"msg\":\"지금은 대기열에 들어갈 수 없습니다\"}"))
                .on("/42/queue/consume", ex -> json(ex, 429, "{\"success\":\"false\",\"code\":\"QUEUE_006\",\"msg\":\"가득\"}"))) {

            FQSSdkImpl sdk = new FQSSdkImpl(new FQSSdkConfig(properties(server.url())));

            assertThatThrownBy(sdk::enqueue)
                    .isInstanceOfSatisfying(FQSQueueClosedException.class, e -> assertThat(e.getErrorCode()).isEqualTo("QUEUE_005"));
            assertThatThrownBy(() -> sdk.dequeue(1)).isInstanceOf(FQSRateLimitedException.class);
        }
    }

    @Test
    void 응답이_늦으면_타임아웃으로_끊는다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> {
                    Thread.sleep(3_000);
                    json(ex, 400, NOT_IN_QUEUE);
                })) {

            long start = System.nanoTime();
            assertThatThrownBy(() -> new FQSSdkConfig(properties(server.url())))
                    .isInstanceOf(FQSException.class)
                    .hasMessageContaining("timeout");
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
        }
    }
}

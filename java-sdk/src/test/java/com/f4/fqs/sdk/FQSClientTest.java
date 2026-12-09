package com.f4.fqs.sdk;

import com.f4.fqs.sdk.exception.FQSAuthException;
import com.f4.fqs.sdk.exception.FQSException;
import com.f4.fqs.sdk.exception.FQSNotInQueueException;
import com.f4.fqs.sdk.exception.FQSQueueClosedException;
import com.f4.fqs.sdk.exception.FQSRateLimitedException;
import com.f4.fqs.sdk.exception.FQSUnavailableException;
import com.f4.fqs.sdk.testing.FakeFqsServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static com.f4.fqs.sdk.testing.FakeFqsServer.empty;
import static com.f4.fqs.sdk.testing.FakeFqsServer.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FQSClientTest {

    private static final Duration SHORT = Duration.ofMillis(500);
    private static final String NOT_IN_QUEUE =
            "{\"success\":\"false\",\"code\":\"QUEUE_001\",\"msg\":\"대기열에 존재하지 않는 사용자입니다\"}";
    private static final String GATEWAY_FORBIDDEN =
            "{\"success\":\"false\",\"code\":\"GATEWAY_002\",\"msg\":\"이 대기열에 발급된 secretKey 가 아니거나 이미 닫힌 대기열입니다.\"}";

    private static FQSClient client(String url, StartupCheck check) {
        return FQSClient.builder().serverUrl(url).connectTimeout(SHORT).requestTimeout(SHORT).startupCheck(check).build();
    }

    private static FQSClient client(FakeFqsServer server) {
        return client(server.url(), StartupCheck.FAIL_ON_INVALID_KEY);
    }

    /** 아무도 듣지 않는 포트. 연결이 바로 거절돼요. */
    private static String deadServerUrl() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return "http://127.0.0.1:" + socket.getLocalPort();
        }
    }

    // ---- 여러 큐 (F8) ----

    @Test
    void 클라이언트_하나로_여러_큐를_각자의_키로_부른다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/43/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/add", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":\"concert-1\"}"))
                .on("/43/queue/add", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":\"sports-1\"}"))) {

            FQSClient client = client(server.url() + "/", StartupCheck.FAIL_ON_INVALID_KEY);
            FQSSdk concert = client.queue(42L, "key-a");
            FQSSdk sports = client.queue(43L, "key-b");

            assertThat(concert.enqueue()).isEqualTo("concert-1");
            assertThat(sports.enqueue()).isEqualTo("sports-1");
            assertThat(server.requests).extracting(r -> r.path() + " " + r.secretKey()).containsExactly(
                    "/42/queue/ranks key-a", "/43/queue/ranks key-b", "/42/queue/add key-a", "/43/queue/add key-b");
            assertThat(server.requests.get(0).query()).startsWith("identifier=");
            assertThat(concert.queueId()).isEqualTo(42L);
            assertThat(concert.toString()).doesNotContain("key-a");
        }
    }

    // ---- 시작 확인 (F6) ----

    @Test
    void FQS가_내려가_있어도_기본_설정이면_핸들은_만들어지고_호출할_때_실패한다() throws Exception {
        FQSSdk sdk = client(deadServerUrl(), StartupCheck.FAIL_ON_INVALID_KEY).queue(42L, "key-a");

        assertThatThrownBy(sdk::enqueue)
                .isInstanceOfSatisfying(FQSUnavailableException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(FQSException.NO_STATUS);
                    assertThat(e.isRetryable()).isTrue();
                });
    }

    @Test
    void 키가_틀리면_기본_설정에서는_핸들을_만들_때_실패한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 403, GATEWAY_FORBIDDEN))) {

            assertThatThrownBy(() -> client(server).queue(42L, "wrong"))
                    .isInstanceOfSatisfying(FQSAuthException.class, e -> {
                        assertThat(e.getStatusCode()).isEqualTo(403);
                        assertThat(e.getErrorCode()).isEqualTo("GATEWAY_002");
                        assertThat(e.getMessage()).contains("Invalid secretKey or queueId", "queue 42");
                    });
        }
    }

    @Test
    void WARN이면_키가_틀려도_핸들을_만들고_OFF면_아예_묻지_않는다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> empty(ex, 403))) {

            client(server.url(), StartupCheck.WARN).queue(42L, "wrong");
            assertThat(server.requests).hasSize(1);

            client(server.url(), StartupCheck.OFF).queue(42L, "wrong");
            assertThat(server.requests).hasSize(1);
        }
    }

    @Test
    void verify를_직접_불러_상태를_확인할_수_있다() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> {
                    if (calls.getAndIncrement() == 0) json(ex, 400, NOT_IN_QUEUE);
                    else json(ex, 503, "<html>Service Unavailable</html>");
                })) {

            FQSSdk sdk = client(server).queue(42L, "key-a");

            assertThatThrownBy(sdk::verify).isInstanceOf(FQSUnavailableException.class)
                    .satisfies(e -> assertThat(((FQSException) e).getStatusCode()).isEqualTo(503));
        }
    }

    // ---- 설정 검증 ----

    @Test
    void 설정_실수는_IllegalArgumentException으로_바로_알린다() {
        FQSClient client = client("http://localhost:1", StartupCheck.OFF);

        assertThatThrownBy(() -> client.queue(0L, "key")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("queueId");
        assertThatThrownBy(() -> client.queue(1L, " ")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("secretKey");
        assertThatThrownBy(() -> client(" ", StartupCheck.OFF)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("serverUrl");
        assertThatThrownBy(() -> FQSClient.builder().requestTimeout(Duration.ZERO).build())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("requestTimeout");
    }

    // ---- 예외 계층 (F9) ----

    @Test
    void 거절_사유별로_예외_타입이_나뉜다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/add", ex -> json(ex, 429,
                        "{\"success\":\"false\",\"code\":\"QUEUE_006\",\"msg\":\"대기열이 가득 찼습니다\"}"))
                .on("/42/queue/consume", ex -> json(ex, 409,
                        "{\"success\":\"false\",\"code\":\"QUEUE_008\",\"msg\":\"지금은 입장 처리를 할 수 없는 대기열입니다\"}"))) {

            FQSSdk sdk = client(server).queue(42L, "key-a");

            assertThatThrownBy(sdk::enqueue).isInstanceOf(FQSRateLimitedException.class)
                    .satisfies(e -> assertThat(((FQSException) e).isRetryable()).isTrue());
            assertThatThrownBy(() -> sdk.dequeue(1)).isInstanceOf(FQSQueueClosedException.class)
                    .satisfies(e -> assertThat(((FQSException) e).isRetryable()).isFalse());
            assertThatThrownBy(() -> sdk.retrieveQueueRank(UUID.randomUUID())).isInstanceOf(FQSNotInQueueException.class);
        }
    }

    @Test
    void 쓰는_도중_큐가_닫혀_본문_없는_403이_오면_인증_예외로_던진다() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> {
                    if (calls.getAndIncrement() == 0) json(ex, 400, NOT_IN_QUEUE); // 시작 확인은 통과
                    else empty(ex, 403);                                           // 그 뒤 큐가 닫힘
                })) {

            FQSSdk sdk = client(server).queue(42L, "key-a");

            assertThatThrownBy(() -> sdk.retrieveQueueRank(UUID.randomUUID()))
                    .isInstanceOfSatisfying(FQSAuthException.class, e -> {
                        assertThat(e.getStatusCode()).isEqualTo(403);
                        assertThat(e.getErrorCode()).isNull();
                        assertThat(e.getMessage()).contains("secret key is not valid");
                    });
        }
    }

    @Test
    void 분류되지_않은_에러는_코드와_메시지를_담은_FQSException_그대로다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/consume", ex -> json(ex, 400,
                        "{\"success\":\"false\",\"code\":\"QUEUE_007\",\"msg\":\"한 번에 입장시킬 수 있는 인원을 넘었습니다\"}"))) {

            FQSSdk sdk = client(server).queue(42L, "key-a");

            assertThatThrownBy(() -> sdk.dequeue(5000))
                    .isExactlyInstanceOf(FQSException.class)
                    .satisfies(e -> {
                        FQSException fe = (FQSException) e;
                        assertThat(fe.getStatusCode()).isEqualTo(400);
                        assertThat(fe.getErrorCode()).isEqualTo("QUEUE_007");
                        assertThat(fe.getMessage()).contains("QUEUE_007");
                        assertThat(fe.isRetryable()).isFalse();
                    });
        }
    }

    @Test
    void 응답이_늦으면_타임아웃으로_끊고_FQS_장애로_분류한다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/consume", ex -> {
                    Thread.sleep(3_000);
                    json(ex, 200, "{\"success\":\"true\",\"data\":[]}");
                })) {

            FQSSdk sdk = client(server).queue(42L, "key-a");
            long start = System.nanoTime();

            assertThatThrownBy(() -> sdk.dequeue(1))
                    .isInstanceOf(FQSUnavailableException.class)
                    .hasMessageContaining("timeout");
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
        }
    }

    // ---- 응답 해석 ----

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

            FQSSdk sdk = client(server).queue(42L, "key-a");

            QueueRank w = sdk.retrieveQueueRank(waiting);
            assertThat(w.getStatus()).isEqualTo(QueueRank.Status.WAITING);
            assertThat(w.getRank()).isEqualTo(250L);
            assertThat(w.getPollAfterSeconds()).isEqualTo(5);
            assertThat(sdk.retrieveQueueRank(admitted).isAdmitted()).isTrue();
            assertThat(sdk.awaitAdmission(admitted, Duration.ofSeconds(1)).isAdmitted()).isTrue();
        }
    }

    @Test
    void dequeue에_size를_비우면_서버_기본값을_쓴다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/42/queue/consume", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":[\"a\"]}"))) {

            List<String> admitted = client(server).queue(42L, "key-a").dequeue(null);

            assertThat(admitted).containsExactly("a");
            assertThat(server.requests.get(1).query()).isNull();
        }
    }
}

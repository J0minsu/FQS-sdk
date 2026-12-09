package com.f4.fqs.sdk.spring;

import com.f4.fqs.sdk.FQSClient;
import com.f4.fqs.sdk.FQSSdk;
import com.f4.fqs.sdk.StartupCheck;
import com.f4.fqs.sdk.exception.FQSAuthException;
import com.f4.fqs.sdk.exception.FQSUnavailableException;
import com.f4.fqs.sdk.testing.FakeFqsServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.io.IOException;
import java.net.ServerSocket;

import static com.f4.fqs.sdk.testing.FakeFqsServer.empty;
import static com.f4.fqs.sdk.testing.FakeFqsServer.json;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 실제 Spring 컨텍스트를 띄우지 않고 자동 구성만 검증해요 (ApplicationContextRunner). */
class FQSAutoConfigurationTest {

    private static final String NOT_IN_QUEUE =
            "{\"success\":\"false\",\"code\":\"QUEUE_001\",\"msg\":\"대기열에 존재하지 않는 사용자입니다\"}";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(FQSAutoConfiguration.class))
            .withPropertyValues("f4.fqs.connect-timeout=500ms", "f4.fqs.request-timeout=500ms");

    private static String deadServerUrl() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return "http://127.0.0.1:" + socket.getLocalPort();
        }
    }

    @Test
    void 큐_설정이_없으면_클라이언트와_빈_목록만_만든다() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(FQSClient.class).hasSingleBean(FQSQueues.class).doesNotHaveBean(FQSSdk.class);
            assertThat(context.getBean(FQSQueues.class).names()).isEmpty();
            assertThat(context.getBean(FQSClient.class).startupCheck()).isEqualTo(StartupCheck.FAIL_ON_INVALID_KEY);
        });
    }

    @Test
    void FQS가_내려가_있어도_앱은_뜨고_호출할_때_장애_예외가_난다() throws Exception {
        runner.withPropertyValues("f4.fqs.server-url=" + deadServerUrl(), "f4.fqs.queue-id=42", "f4.fqs.secret-key=key-a")
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(FQSSdk.class);
                    assertThatThrownBy(() -> context.getBean(FQSSdk.class).enqueue())
                            .isInstanceOf(FQSUnavailableException.class);
                });
    }

    @Test
    void 키가_틀리면_기본_설정에서는_기동이_실패하고_WARN이면_뜬다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer().on("/42/queue/ranks", ex -> empty(ex, 403))) {
            ApplicationContextRunner wrongKey = runner.withPropertyValues(
                    "f4.fqs.server-url=" + server.url(), "f4.fqs.queue-id=42", "f4.fqs.secret-key=wrong");

            wrongKey.run(context -> assertThat(context).hasFailed()
                    .getFailure().rootCause().isInstanceOf(FQSAuthException.class));
            wrongKey.withPropertyValues("f4.fqs.startup-check=warn")
                    .run(context -> assertThat(context).hasNotFailed().hasSingleBean(FQSSdk.class));
        }
    }

    @Test
    void 여러_큐를_이름으로_설정하고_각자의_키로_부른다() throws Exception {
        try (FakeFqsServer server = new FakeFqsServer()
                .on("/42/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/43/queue/ranks", ex -> json(ex, 400, NOT_IN_QUEUE))
                .on("/43/queue/add", ex -> json(ex, 200, "{\"success\":\"true\",\"data\":\"sports-1\"}"))) {

            runner.withPropertyValues("f4.fqs.server-url=" + server.url(),
                            "f4.fqs.queues.concert.queue-id=42", "f4.fqs.queues.concert.secret-key=key-a",
                            "f4.fqs.queues.sports.queue-id=43", "f4.fqs.queues.sports.secret-key=key-b")
                    .run(context -> {
                        // 이름 붙인 큐만 있으면 단일 FQSSdk 빈은 만들지 않아요 (어느 큐인지 모호하니까).
                        assertThat(context).hasNotFailed().doesNotHaveBean(FQSSdk.class);
                        FQSQueues queues = context.getBean(FQSQueues.class);

                        assertThat(queues.names()).containsExactly("concert", "sports");
                        assertThat(queues.get("concert").queueId()).isEqualTo(42L);
                        assertThat(queues.get("sports").enqueue()).isEqualTo("sports-1");
                        assertThat(server.requests.get(server.requests.size() - 1).secretKey()).isEqualTo("key-b");
                        assertThatThrownBy(() -> queues.get("concrt"))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessageContaining("[concert, sports]");
                    });
        }
    }

    @Test
    void 키가_빠진_설정_실수는_기동에서_바로_알린다() {
        runner.withPropertyValues("f4.fqs.startup-check=off", "f4.fqs.queues.concert.queue-id=42")
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().rootCause().isInstanceOf(IllegalArgumentException.class).hasMessageContaining("secretKey"));
    }

    @Test
    void 고객이_만든_FQSClient_빈이_있으면_그걸_쓴다() {
        FQSClient custom = FQSClient.builder().serverUrl("http://custom:1").startupCheck(StartupCheck.OFF).build();
        runner.withBean(FQSClient.class, () -> custom)
                .withPropertyValues("f4.fqs.queue-id=42", "f4.fqs.secret-key=key-a")
                .run(context -> {
                    assertThat(context.getBean(FQSClient.class)).isSameAs(custom);
                    assertThat(context.getBean(FQSSdk.class).toString()).contains("http://custom:1/42/queue");
                });
    }
}

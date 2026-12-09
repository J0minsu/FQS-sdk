package com.f4.fqs.sdk.internal;

import com.f4.fqs.sdk.QueueRank;
import com.f4.fqs.sdk.exception.FQSAdmissionTimeoutException;
import com.f4.fqs.sdk.exception.FQSAuthException;
import com.f4.fqs.sdk.exception.FQSUnavailableException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import static com.f4.fqs.sdk.QueueRank.Status.ADMITTED;
import static com.f4.fqs.sdk.QueueRank.Status.WAITING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdmissionPollerTest {

    /** 실제로 자지 않고 가짜 시계만 앞으로 돌려요. */
    private final AtomicLong now = new AtomicLong();
    private final List<Duration> sleeps = new ArrayList<>();

    /** 답 목록을 차례로 돌려줘요. 항목이 예외면 던져요. */
    private AdmissionPoller poller(Deque<Object> answers) {
        Supplier<QueueRank> fetch = () -> {
            Object next = answers.poll();
            if (next instanceof RuntimeException e) throw e;
            return (QueueRank) next;
        };
        return new AdmissionPoller(fetch, d -> {
            sleeps.add(d);
            now.addAndGet(d.toNanos());
        }, now::get);
    }

    private static FQSUnavailableException down() {
        return new FQSUnavailableException("connection refused", null);
    }

    @Test
    void 서버가_권한_간격만큼_쉬면서_입장할_때까지_묻는다() {
        Deque<Object> answers = new ArrayDeque<>(List.of(
                new QueueRank(WAITING, 1500, 10),
                new QueueRank(WAITING, 300, 5),
                new QueueRank(WAITING, 20, 2),
                new QueueRank(ADMITTED, 0, 0)));
        List<Long> seen = new ArrayList<>();

        QueueRank result = poller(answers).await(Duration.ofMinutes(5), r -> seen.add(r.getRank()));

        assertThat(result.isAdmitted()).isTrue();
        assertThat(sleeps).containsExactly(Duration.ofSeconds(10), Duration.ofSeconds(5), Duration.ofSeconds(2));
        assertThat(seen).containsExactly(1500L, 300L, 20L, 0L);
    }

    @Test
    void 서버가_0초를_줘도_최소_간격은_지킨다() {
        Deque<Object> answers = new ArrayDeque<>(List.of(
                new QueueRank(WAITING, 1, 0),
                new QueueRank(ADMITTED, 0, 0)));

        poller(answers).await(Duration.ofMinutes(1), null);

        assertThat(sleeps).containsExactly(Duration.ofSeconds(1));
    }

    @Test
    void 시간_안에_입장하지_못하면_타임아웃_예외를_던지고_남은_시간보다_오래_쉬지_않는다() {
        Deque<Object> answers = new ArrayDeque<>();
        for (int i = 0; i < 10; i++) answers.add(new QueueRank(WAITING, 5000, 10));

        assertThatThrownBy(() -> poller(answers).await(Duration.ofSeconds(15), null))
                .isInstanceOfSatisfying(FQSAdmissionTimeoutException.class, e -> {
                    assertThat(e.getMessage()).contains("5000");
                    assertThat(e.getLastRank().getRank()).isEqualTo(5000L);
                    assertThat(e.getCause()).isNull();
                });
        assertThat(sleeps).containsExactly(Duration.ofSeconds(10), Duration.ofSeconds(5));
    }

    @Test
    void 이미_입장했으면_바로_돌아온다() {
        Deque<Object> answers = new ArrayDeque<>(List.of(new QueueRank(ADMITTED, 0, 0)));

        assertThat(poller(answers).await(Duration.ZERO, null).isAdmitted()).isTrue();
        assertThat(sleeps).isEmpty();
    }

    @Test
    void 일시적인_장애는_간격을_두배씩_늘리며_견디고_회복되면_원래_간격으로_돌아온다() {
        Deque<Object> answers = new ArrayDeque<>(List.of(
                down(), down(), down(),
                new QueueRank(WAITING, 10, 2),
                down(),
                new QueueRank(ADMITTED, 0, 0)));

        QueueRank result = poller(answers).await(Duration.ofMinutes(1), null);

        assertThat(result.isAdmitted()).isTrue();
        assertThat(sleeps).containsExactly(
                Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(4), // 장애 중 백오프
                Duration.ofSeconds(2),                                              // 서버가 권한 간격
                Duration.ofSeconds(1));                                             // 백오프가 처음부터 다시
    }

    @Test
    void 장애가_끝나지_않으면_마지막_오류를_원인으로_담아_타임아웃() {
        Deque<Object> answers = new ArrayDeque<>();
        for (int i = 0; i < 20; i++) answers.add(down());

        assertThatThrownBy(() -> poller(answers).await(Duration.ofSeconds(30), null))
                .isInstanceOfSatisfying(FQSAdmissionTimeoutException.class, e -> {
                    assertThat(e.getLastRank()).isNull();
                    assertThat(e.getCause()).isInstanceOf(FQSUnavailableException.class);
                });
        // 1 + 2 + 4 + 8 + 10(상한) + 5(남은 시간) = 30초
        assertThat(sleeps).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(4),
                Duration.ofSeconds(8), Duration.ofSeconds(10), Duration.ofSeconds(5));
    }

    @Test
    void 기다려도_나아지지_않는_실패는_바로_던진다() {
        Deque<Object> answers = new ArrayDeque<>(List.of(
                new QueueRank(WAITING, 10, 2),
                new FQSAuthException(403, "GATEWAY_002", "closed")));

        assertThatThrownBy(() -> poller(answers).await(Duration.ofMinutes(1), null)).isInstanceOf(FQSAuthException.class);
        assertThat(sleeps).containsExactly(Duration.ofSeconds(2));
    }
}

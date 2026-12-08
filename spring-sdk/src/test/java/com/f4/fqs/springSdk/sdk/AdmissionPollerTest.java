package com.f4.fqs.springSdk.sdk;

import com.f4.fqs.springSdk.exception.FQSTimeoutException;
import com.f4.fqs.springSdk.response.QueueRank;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static com.f4.fqs.springSdk.response.QueueRank.Status.ADMITTED;
import static com.f4.fqs.springSdk.response.QueueRank.Status.WAITING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdmissionPollerTest {

    /** 실제로 자지 않고 가짜 시계만 앞으로 돌려요. */
    private final AtomicLong now = new AtomicLong();
    private final List<Duration> sleeps = new ArrayList<>();

    private AdmissionPoller poller(Deque<QueueRank> answers) {
        return new AdmissionPoller(answers::poll, d -> {
            sleeps.add(d);
            now.addAndGet(d.toNanos());
        }, now::get, Duration.ofSeconds(1));
    }

    @Test
    void 서버가_권한_간격만큼_쉬면서_입장할_때까지_묻는다() {
        Deque<QueueRank> answers = new ArrayDeque<>(List.of(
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
        Deque<QueueRank> answers = new ArrayDeque<>(List.of(
                new QueueRank(WAITING, 1, 0),
                new QueueRank(ADMITTED, 0, 0)));

        poller(answers).await(Duration.ofMinutes(1), null);

        assertThat(sleeps).containsExactly(Duration.ofSeconds(1));
    }

    @Test
    void 시간_안에_입장하지_못하면_타임아웃_예외를_던지고_남은_시간보다_오래_쉬지_않는다() {
        Deque<QueueRank> answers = new ArrayDeque<>();
        for (int i = 0; i < 10; i++) answers.add(new QueueRank(WAITING, 5000, 10));

        assertThatThrownBy(() -> poller(answers).await(Duration.ofSeconds(15), null))
                .isInstanceOf(FQSTimeoutException.class)
                .hasMessageContaining("5000");
        assertThat(sleeps).containsExactly(Duration.ofSeconds(10), Duration.ofSeconds(5));
    }

    @Test
    void 이미_입장했으면_바로_돌아온다() {
        Deque<QueueRank> answers = new ArrayDeque<>(List.of(new QueueRank(ADMITTED, 0, 0)));

        assertThat(poller(answers).await(Duration.ZERO, null).isAdmitted()).isTrue();
        assertThat(sleeps).isEmpty();
    }
}

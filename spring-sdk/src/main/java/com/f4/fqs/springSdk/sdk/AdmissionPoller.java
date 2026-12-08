package com.f4.fqs.springSdk.sdk;

import com.f4.fqs.springSdk.exception.FQSException;
import com.f4.fqs.springSdk.exception.FQSTimeoutException;
import com.f4.fqs.springSdk.response.QueueRank;

import java.time.Duration;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * {@code awaitAdmission} 의 폴링 루프. HTTP 와 분리해서 시간과 대기를 바꿔 끼울 수 있게 했어요 (테스트용).
 * <p>
 * 서버가 알려 준 {@code pollAfterSeconds} 만큼 쉬고 다시 물어요. 서버 값이 0 이하이거나 비정상이면 최소 간격을 지켜서
 * 서버를 두드리지 않게 해요. 남은 시간보다 오래 쉬지는 않아요.
 */
final class AdmissionPoller {

    static final Duration MIN_INTERVAL = Duration.ofSeconds(1);

    interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    private final Supplier<QueueRank> fetch;
    private final Sleeper sleeper;
    private final LongSupplier nanoClock;
    private final Duration minInterval;

    AdmissionPoller(Supplier<QueueRank> fetch, Sleeper sleeper, LongSupplier nanoClock, Duration minInterval) {
        this.fetch = fetch;
        this.sleeper = sleeper;
        this.nanoClock = nanoClock;
        this.minInterval = minInterval;
    }

    static AdmissionPoller real(Supplier<QueueRank> fetch) {
        return new AdmissionPoller(fetch, d -> Thread.sleep(d.toMillis()), System::nanoTime, MIN_INTERVAL);
    }

    QueueRank await(Duration timeout, Consumer<QueueRank> onUpdate) {
        if (timeout == null || timeout.isNegative()) {
            throw new FQSException("timeout must be zero or positive");
        }
        long deadline = nanoClock.getAsLong() + timeout.toNanos();

        while (true) {
            QueueRank rank = fetch.get();
            if (onUpdate != null) {
                onUpdate.accept(rank);
            }
            if (rank.isAdmitted()) {
                return rank;
            }

            long remaining = deadline - nanoClock.getAsLong();
            if (remaining <= 0) {
                throw new FQSTimeoutException("Not admitted within " + timeout + ". Last rank: " + rank.getRank());
            }

            Duration suggested = Duration.ofSeconds(Math.max(0, rank.getPollAfterSeconds()));
            Duration wait = suggested.compareTo(minInterval) < 0 ? minInterval : suggested;
            if (wait.toNanos() > remaining) {
                wait = Duration.ofNanos(remaining);
            }
            try {
                sleeper.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new FQSException("Interrupted while waiting for admission", e);
            }
        }
    }
}

package com.f4.fqs.sdk.internal;

import com.f4.fqs.sdk.QueueRank;
import com.f4.fqs.sdk.exception.FQSAdmissionTimeoutException;
import com.f4.fqs.sdk.exception.FQSException;

import java.time.Duration;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * {@code awaitAdmission} 의 폴링 루프. HTTP 와 분리해서 시간과 대기를 바꿔 끼울 수 있게 했어요 (테스트용).
 * <ul>
 *   <li>서버가 알려 준 {@code pollAfterSeconds} 만큼 쉬고 다시 물어요. 0 이하이거나 비정상이면 최소 간격을 지켜요.</li>
 *   <li>일시적인 실패({@link FQSException#isRetryable()})는 기다리는 도중의 네트워크 한 번 끊김으로 몇 분짜리 대기를
 *       날리지 않도록 삼키고, 최소 간격부터 두 배씩(최대 {@link #MAX_BACKOFF}) 늘려 가며 다시 물어요.
 *       순번 조회는 읽기 전용이라 몇 번을 다시 보내도 안전해요.</li>
 *   <li>그 밖의 실패(키 무효, 큐 닫힘, 대기열에 없음)는 기다려도 나아지지 않아서 바로 던져요.</li>
 *   <li>남은 시간보다 오래 쉬지 않아요.</li>
 * </ul>
 */
final class AdmissionPoller {

    static final Duration MIN_INTERVAL = Duration.ofSeconds(1);
    static final Duration MAX_BACKOFF = Duration.ofSeconds(10);

    interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    private final Supplier<QueueRank> fetch;
    private final Sleeper sleeper;
    private final LongSupplier nanoClock;

    AdmissionPoller(Supplier<QueueRank> fetch, Sleeper sleeper, LongSupplier nanoClock) {
        this.fetch = fetch;
        this.sleeper = sleeper;
        this.nanoClock = nanoClock;
    }

    static AdmissionPoller real(Supplier<QueueRank> fetch) {
        return new AdmissionPoller(fetch, d -> Thread.sleep(d.toMillis()), System::nanoTime);
    }

    QueueRank await(Duration timeout, Consumer<QueueRank> onUpdate) {
        if (timeout == null || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be zero or positive");
        }
        long deadline = nanoClock.getAsLong() + timeout.toNanos();
        QueueRank last = null;
        FQSException lastError = null;
        Duration backoff = MIN_INTERVAL;

        while (true) {
            Duration wait;
            try {
                QueueRank rank = fetch.get();
                last = rank;
                lastError = null;
                backoff = MIN_INTERVAL;
                if (onUpdate != null) {
                    onUpdate.accept(rank);
                }
                if (rank.isAdmitted()) {
                    return rank;
                }
                Duration suggested = Duration.ofSeconds(Math.max(0, rank.getPollAfterSeconds()));
                wait = max(suggested, MIN_INTERVAL);
            } catch (FQSException e) {
                if (!e.isRetryable()) {
                    throw e;
                }
                lastError = e;
                wait = backoff;
                backoff = min(backoff.multipliedBy(2), MAX_BACKOFF);
            }

            long remaining = deadline - nanoClock.getAsLong();
            if (remaining <= 0) {
                throw new FQSAdmissionTimeoutException(timeoutMessage(timeout, last, lastError), last, lastError);
            }
            sleep(min(wait, Duration.ofNanos(remaining)));
        }
    }

    private static String timeoutMessage(Duration timeout, QueueRank last, FQSException lastError) {
        StringBuilder message = new StringBuilder("Not admitted within ").append(timeout);
        if (last != null) {
            message.append(". Last rank: ").append(last.getRank());
        }
        if (lastError != null) {
            message.append(". Last error: ").append(lastError.getMessage());
        }
        return message.toString();
    }

    private void sleep(Duration wait) {
        try {
            sleeper.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FQSException("Interrupted while waiting for admission", e);
        }
    }

    private static Duration max(Duration a, Duration b) {
        return a.compareTo(b) >= 0 ? a : b;
    }

    private static Duration min(Duration a, Duration b) {
        return a.compareTo(b) <= 0 ? a : b;
    }
}

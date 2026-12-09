package com.f4.fqs.sdk.exception;

import com.f4.fqs.sdk.QueueRank;

/**
 * {@code awaitAdmission} 이 정한 시간 안에 입장하지 못했어요. 대기열에서 빠진 건 아니라서 계속 기다릴 수 있어요.
 * <p>
 * 마지막으로 받은 순번은 {@link #getLastRank()} 로 알 수 있어요 (한 번도 받지 못했으면 null).
 * 기다리는 동안 FQS 가 응답하지 않았다면 그 마지막 오류가 {@link #getCause()} 에 들어 있어요.
 */
public class FQSAdmissionTimeoutException extends FQSException {

    private final transient QueueRank lastRank;

    public FQSAdmissionTimeoutException(String message, QueueRank lastRank, Throwable cause) {
        super(message, cause);
        this.lastRank = lastRank;
    }

    public QueueRank getLastRank() {
        return lastRank;
    }
}

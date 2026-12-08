package com.f4.fqs.springSdk.exception;

/** {@code awaitAdmission} 이 정한 시간 안에 입장하지 못했어요. 대기열에서 빠진 건 아니라서 계속 기다릴 수 있어요. */
public class FQSTimeoutException extends FQSException {
    public FQSTimeoutException(String message) {
        super(message);
    }
}

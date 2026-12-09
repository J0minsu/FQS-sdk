package com.f4.fqs.sdk.exception;

/**
 * 대기열이 가득 찼거나(QUEUE_006) 요청이 너무 많아요(429). 잠시 뒤 다시 시도하면 돼요.
 */
public class FQSRateLimitedException extends FQSException {

    public FQSRateLimitedException(int statusCode, String errorCode, String message) {
        super(statusCode, errorCode, message);
    }

    @Override
    public boolean isRetryable() {
        return true;
    }
}

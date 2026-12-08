package com.f4.fqs.springSdk.exception;

import java.util.Set;

/** HTTP 상태 코드와 FQS 에러 코드로 알맞은 예외 타입을 골라요. 모두 {@link FQSException} 의 하위 타입이라 기존 catch 는 그대로 동작해요. */
public final class FQSExceptions {

    private static final Set<String> QUEUE_CLOSED_CODES = Set.of("QUEUE_004", "QUEUE_005", "QUEUE_008");
    private static final String QUEUE_FULL_CODE = "QUEUE_006";

    private FQSExceptions() {
    }

    public static FQSException of(int statusCode, String errorCode, String message) {
        if (errorCode != null && QUEUE_CLOSED_CODES.contains(errorCode)) {
            return new FQSQueueClosedException(statusCode, errorCode, message);
        }
        if (QUEUE_FULL_CODE.equals(errorCode) || statusCode == 429) {
            return new FQSRateLimitedException(statusCode, errorCode, message);
        }
        if (statusCode == 401 || statusCode == 403) {
            return new FQSAuthException(statusCode, errorCode, message);
        }
        return new FQSException(statusCode, errorCode, message, null);
    }
}

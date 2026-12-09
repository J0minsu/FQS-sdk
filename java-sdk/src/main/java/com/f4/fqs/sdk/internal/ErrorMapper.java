package com.f4.fqs.sdk.internal;

import com.f4.fqs.sdk.exception.FQSAuthException;
import com.f4.fqs.sdk.exception.FQSException;
import com.f4.fqs.sdk.exception.FQSNotInQueueException;
import com.f4.fqs.sdk.exception.FQSQueueClosedException;
import com.f4.fqs.sdk.exception.FQSRateLimitedException;
import com.f4.fqs.sdk.exception.FQSUnavailableException;

import java.util.Set;

/**
 * HTTP 상태 코드와 FQS 에러 코드로 알맞은 예외 타입을 골라요.
 * 에러 코드가 상태 코드보다 구체적이라서 먼저 봐요 (예: 같은 409 라도 QUEUE_003 과 QUEUE_008 은 사유가 달라요).
 */
final class ErrorMapper {

    static final String NOT_IN_QUEUE = "QUEUE_001";
    private static final Set<String> QUEUE_CLOSED = Set.of("QUEUE_004", "QUEUE_005", "QUEUE_008");
    private static final String QUEUE_FULL = "QUEUE_006";

    private ErrorMapper() {
    }

    static FQSException map(int statusCode, String errorCode, String message) {
        if (NOT_IN_QUEUE.equals(errorCode)) {
            return new FQSNotInQueueException(statusCode, errorCode, message);
        }
        if (errorCode != null && QUEUE_CLOSED.contains(errorCode)) {
            return new FQSQueueClosedException(statusCode, errorCode, message);
        }
        if (QUEUE_FULL.equals(errorCode) || statusCode == 429) {
            return new FQSRateLimitedException(statusCode, errorCode, message);
        }
        if (statusCode == 401 || statusCode == 403) {
            return new FQSAuthException(statusCode, errorCode, message);
        }
        if (statusCode >= 500) {
            return new FQSUnavailableException(statusCode, errorCode, message);
        }
        return new FQSException(statusCode, errorCode, message);
    }

    static String describeStatus(int status) {
        return switch (status) {
            case 401 -> "Unauthorized (401): the X-Secret-Key header is missing";
            case 403 -> "Forbidden (403): the secret key is not valid for this queue. Check secretKey and queueId (the queue may also be closed)";
            case 404 -> "Not found (404): check serverUrl and queueId";
            case 429 -> "Too many requests (429): the queue is full";
            case 502, 503, 504 -> "FQS is unavailable (HTTP " + status + ")";
            default -> "FQS request failed with HTTP " + status;
        };
    }
}

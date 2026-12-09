package com.f4.fqs.sdk.exception;

/**
 * FQS 호출이 실패하면 던지는 예외의 최상위 타입이에요. 모든 SDK 예외가 이 타입을 상속해서 {@code catch (FQSException e)} 하나로
 * 전부 잡을 수 있고, 사유별로 다르게 처리하고 싶으면 하위 타입을 잡으면 돼요.
 *
 * <pre>
 * FQSException
 * ├─ FQSUnavailableException        FQS 에 닿지 않음 (연결 실패, 타임아웃, 5xx)   재시도 가능
 * ├─ FQSRateLimitedException        대기열이 가득 참 (QUEUE_006, 429)            재시도 가능
 * ├─ FQSAuthException               secretKey 가 없거나 이 큐의 키가 아님 (401, 403)
 * ├─ FQSQueueClosedException        큐가 없거나 끝났거나 지금은 받지 않음 (QUEUE_004/005/008)
 * ├─ FQSNotInQueueException         대기표가 대기열에 없음 (QUEUE_001)
 * └─ FQSAdmissionTimeoutException   awaitAdmission 이 정한 시간 안에 입장하지 못함
 * </pre>
 *
 * 그 밖의 실패(잘못된 요청 QUEUE_002/007, 해석할 수 없는 응답 등)는 이 타입 그대로 던져요.
 * <p>
 * 서버가 응답을 준 경우 {@link #getStatusCode()} 로 HTTP 상태 코드를, 에러 본문이 있으면 {@link #getErrorCode()} 로
 * FQS 에러 코드(예: {@code QUEUE_006}, {@code GATEWAY_002})를 알 수 있어요. 응답이 없으면 상태 코드는 {@link #NO_STATUS}(-1) 예요.
 * <p>
 * 설정 값이 잘못된 경우(빈 serverUrl, 0 이하의 queueId 등)는 이 예외가 아니라 {@link IllegalArgumentException} 이에요.
 */
public class FQSException extends RuntimeException {

    public static final int NO_STATUS = -1;

    private final int statusCode;
    private final String errorCode;

    public FQSException(String message) {
        this(NO_STATUS, null, message, null);
    }

    public FQSException(String message, Throwable cause) {
        this(NO_STATUS, null, message, cause);
    }

    public FQSException(int statusCode, String errorCode, String message) {
        this(statusCode, errorCode, message, null);
    }

    public FQSException(int statusCode, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.errorCode = errorCode;
    }

    /** HTTP 상태 코드. 응답을 받지 못했으면 {@link #NO_STATUS}. */
    public int getStatusCode() {
        return statusCode;
    }

    /** FQS 에러 코드. 본문이 없는 응답이나 연결 실패면 null 이에요. */
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * 잠시 뒤 같은 요청을 다시 보내면 성공할 수 있는 일시적인 실패인지 알려 줘요.
     * <p>
     * 주의: {@code enqueue}/{@code dequeue} 는 멱등하지 않아요. 타임아웃은 "요청이 서버에 닿았는지 모름"이라서,
     * 다시 보내면 두 번 처리될 수 있어요 (대기표가 두 장 생기거나 두 번 입장 처리). 순번 조회는 몇 번을 다시 보내도 안전해요.
     */
    public boolean isRetryable() {
        return false;
    }
}

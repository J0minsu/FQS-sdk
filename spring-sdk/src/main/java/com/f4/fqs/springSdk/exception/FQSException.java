package com.f4.fqs.springSdk.exception;

/**
 * FQS 호출이 실패했을 때 던지는 예외예요.
 * 서버가 HTTP 응답을 준 경우 {@link #getStatusCode()} 로 상태 코드를 알 수 있고,
 * 연결 실패나 타임아웃처럼 응답이 없으면 {@link #NO_STATUS}(-1) 이에요.
 * 서버가 에러 본문을 준 경우 {@link #getErrorCode()} 로 FQS 에러 코드(예: QUEUE_003 = 이미 입장함)를 알 수 있어요.
 */
public class FQSException extends RuntimeException {

    public static final int NO_STATUS = -1;

    private final int statusCode;
    private final String errorCode;

    public FQSException(String message, Throwable cause) {
        this(NO_STATUS, message, cause);
    }

    public FQSException(String message) {
        this(NO_STATUS, message, null);
    }

    public FQSException(Throwable cause) {
        this(NO_STATUS, cause == null ? null : cause.getMessage(), cause);
    }

    public FQSException(int statusCode, String message) {
        this(statusCode, message, null);
    }

    public FQSException(int statusCode, String message, Throwable cause) {
        this(statusCode, null, message, cause);
    }

    public FQSException(int statusCode, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.errorCode = errorCode;
    }

    public int getStatusCode() {
        return statusCode;
    }

    /** FQS 에러 코드. 본문이 없는 응답이나 연결 실패면 null 이에요. */
    public String getErrorCode() {
        return errorCode;
    }
}

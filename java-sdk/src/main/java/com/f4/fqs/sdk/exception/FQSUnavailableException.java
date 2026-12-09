package com.f4.fqs.sdk.exception;

/**
 * FQS 에 닿지 않았어요. 연결 실패, 응답 타임아웃, 게이트웨이나 큐 서버의 5xx 가 여기에 해당해요.
 * <p>
 * 고객 서비스가 "FQS 가 죽었을 때 어떻게 할지"(에러 페이지, 대기열 없이 통과 등)를 정하는 지점이에요.
 * 일시적인 실패라 {@link #isRetryable()} 은 true 예요. 단, 응답 타임아웃이면 요청이 이미 처리됐을 수도 있어요.
 */
public class FQSUnavailableException extends FQSException {

    public FQSUnavailableException(String message, Throwable cause) {
        super(NO_STATUS, null, message, cause);
    }

    public FQSUnavailableException(int statusCode, String errorCode, String message) {
        super(statusCode, errorCode, message, null);
    }

    @Override
    public boolean isRetryable() {
        return true;
    }
}

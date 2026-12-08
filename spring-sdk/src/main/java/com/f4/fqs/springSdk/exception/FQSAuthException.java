package com.f4.fqs.springSdk.exception;

/**
 * secretKey 가 없거나(401), 이 큐에 발급된 키가 아니거나 큐가 닫혀서 키가 무효가 된 경우(403)예요.
 * 재시도해도 소용없어요. secretKey 와 queueId 설정을 확인하세요.
 */
public class FQSAuthException extends FQSException {
    public FQSAuthException(int statusCode, String errorCode, String message) {
        super(statusCode, errorCode, message, null);
    }
}

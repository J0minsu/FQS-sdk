package com.f4.fqs.sdk.exception;

/**
 * 순번을 물어본 대기표가 대기열에 없어요(QUEUE_001). 잘못된 identifier 이거나, 입장 기록이 만료된 경우예요.
 * 사용자를 다시 줄 세우려면 {@code enqueue()} 로 새 대기표를 받아요.
 */
public class FQSNotInQueueException extends FQSException {

    public FQSNotInQueueException(int statusCode, String errorCode, String message) {
        super(statusCode, errorCode, message);
    }
}

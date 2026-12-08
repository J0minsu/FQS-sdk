package com.f4.fqs.springSdk.exception;

/**
 * 큐가 없거나 끝났거나(QUEUE_004), 지금은 진입/입장 처리를 받지 않는 상태(QUEUE_005, QUEUE_008)예요.
 * 예약제에서는 예약 시간 전후에 이 예외가 날 수 있어요.
 */
public class FQSQueueClosedException extends FQSException {
    public FQSQueueClosedException(int statusCode, String errorCode, String message) {
        super(statusCode, errorCode, message, null);
    }
}

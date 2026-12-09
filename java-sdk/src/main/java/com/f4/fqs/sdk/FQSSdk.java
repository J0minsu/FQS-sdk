package com.f4.fqs.sdk;

import com.f4.fqs.sdk.exception.FQSAdmissionTimeoutException;
import com.f4.fqs.sdk.exception.FQSException;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * FQS 큐 하나를 다루는 핸들이에요. {@link FQSClient#queue(long, String)} 로 받아요.
 * <p>
 * 스레드 안전하고 가벼워서, 애플리케이션 전체에서 큐마다 하나를 만들어 같이 쓰면 돼요 (Spring 이면 빈 하나).
 * 모든 메서드는 실패하면 {@link FQSException} 의 하위 타입을 던져요. 사유별 타입은 {@link FQSException} 문서를 보세요.
 */
public interface FQSSdk {

    /** 이 핸들이 가리키는 큐의 id. */
    long queueId();

    /**
     * 사용자를 줄 세워요.
     * <p>
     * 멱등하지 않아요. 응답 타임아웃({@code FQSUnavailableException})이 나도 서버에는 대기표가 생겼을 수 있어요.
     *
     * @return 대기표 식별자 (UUID 문자열). 순번 조회와 입장 확인에 써요.
     */
    String enqueue();

    /**
     * 맨 앞에서부터 입장시켜요.
     *
     * @param size 입장시킬 인원 (1 ~ 1,000). null 이면 서버 기본값(1명).
     * @return 입장 처리된 대기표 식별자, 먼저 온 순서대로.
     */
    List<String> dequeue(Integer size);

    /**
     * 대기표의 현재 상태를 물어요.
     *
     * @param identifier {@link #enqueue()} 가 준 식별자.
     * @return {@code WAITING}(앞에 있는 사람 수 포함) 또는 {@code ADMITTED}. {@code pollAfterSeconds} 는 다음 조회까지 권장 간격.
     * @throws com.f4.fqs.sdk.exception.FQSNotInQueueException 대기열에 없는 대기표면.
     */
    QueueRank retrieveQueueRank(UUID identifier);

    /**
     * 입장할 때까지 {@link #retrieveQueueRank(UUID)} 를 대신 반복해 줘요. 서버가 권한 {@code pollAfterSeconds} 만큼 쉬면서 물어요.
     * <p>
     * 호출한 스레드를 막아요(blocking). 요청 처리 스레드가 아니라 별도 작업 스레드에서 쓰세요.
     * 기다리는 동안 FQS 에 잠깐 닿지 않거나 대기열이 붐벼도(재시도 가능한 실패) 시간 안에서는 계속 기다려요.
     *
     * @param identifier {@link #enqueue()} 가 준 식별자.
     * @param timeout    전체 대기 시간.
     * @return 마지막으로 받은 {@code ADMITTED} 상태.
     * @throws FQSAdmissionTimeoutException 시간 안에 입장하지 못하면 (아직 줄에 있어요).
     */
    default QueueRank awaitAdmission(UUID identifier, Duration timeout) {
        return awaitAdmission(identifier, timeout, null);
    }

    /**
     * {@link #awaitAdmission(UUID, Duration)} 와 같고, 상태를 받을 때마다 {@code onUpdate} 를 불러요
     * (예: 사용자에게 현재 순번을 보여 줄 때).
     */
    QueueRank awaitAdmission(UUID identifier, Duration timeout, Consumer<QueueRank> onUpdate);

    /**
     * secretKey 가 이 큐에 발급된 키이고 큐가 살아 있는지 FQS 에 물어봐요. 성공하면 조용히 돌아와요.
     * <p>
     * {@link FQSClient#queue(long, String)} 가 {@link StartupCheck} 설정에 따라 이미 한 번 불러요.
     * 헬스 체크 등에서 직접 부를 수도 있어요.
     *
     * @throws com.f4.fqs.sdk.exception.FQSAuthException        키가 틀렸거나 큐가 닫혔으면.
     * @throws com.f4.fqs.sdk.exception.FQSUnavailableException FQS 에 닿지 않으면.
     */
    void verify();
}

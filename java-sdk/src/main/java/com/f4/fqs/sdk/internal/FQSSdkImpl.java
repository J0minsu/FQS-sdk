package com.f4.fqs.sdk.internal;

import com.f4.fqs.sdk.FQSSdk;
import com.f4.fqs.sdk.QueueRank;
import com.f4.fqs.sdk.exception.FQSAuthException;
import com.f4.fqs.sdk.exception.FQSNotInQueueException;
import com.fasterxml.jackson.core.type.TypeReference;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import static com.f4.fqs.sdk.internal.FQSConstants.*;

/**
 * 큐 하나에 대한 {@link FQSSdk} 구현. 상태는 queueId, secretKey 와 공유 HTTP 클라이언트뿐이라 스레드 안전하고,
 * 만들 때 네트워크를 쓰지 않아요. 직접 만들지 말고 {@code FQSClient.queue(...)} 로 받아요.
 */
public final class FQSSdkImpl implements FQSSdk {

    private final FQSHttpClient http;
    private final ResponseHandler responses;
    private final long queueId;
    private final String secretKey;
    private final String baseUrl;

    public FQSSdkImpl(FQSHttpClient http, String serverUrl, long queueId, String secretKey) {
        this.http = Objects.requireNonNull(http);
        this.responses = new ResponseHandler();
        this.queueId = queueId;
        this.secretKey = secretKey;
        this.baseUrl = UrlBuilder.builder(serverUrl)
                .path(String.valueOf(queueId))
                .path(QUEUE_PATH)
                .build();
    }

    @Override
    public long queueId() {
        return queueId;
    }

    @Override
    public String enqueue() {
        return call(ENQUEUE_PATH, POST, new TypeReference<>() {
        });
    }

    @Override
    public List<String> dequeue(Integer size) {
        // size 를 비우면 서버 기본값(1명)을 써요.
        UrlBuilder path = UrlBuilder.builder(DEQUEUE_PATH);
        if (size != null) {
            path.param(SIZE, size.toString());
        }
        return call(path.build(), POST, new TypeReference<>() {
        });
    }

    @Override
    public QueueRank retrieveQueueRank(UUID identifier) {
        Objects.requireNonNull(identifier, "identifier");
        String path = UrlBuilder.builder(RANK_PATH)
                .param(IDENTIFIER, identifier.toString())
                .build();
        return call(path, GET, new TypeReference<>() {
        });
    }

    @Override
    public QueueRank awaitAdmission(UUID identifier, Duration timeout, Consumer<QueueRank> onUpdate) {
        Objects.requireNonNull(identifier, "identifier");
        return AdmissionPoller.real(() -> retrieveQueueRank(identifier)).await(timeout, onUpdate);
    }

    /**
     * 따로 검증 API 를 두지 않고, 없는 대기표로 순번을 물어봐요. 게이트웨이가 키를 통과시키면 큐 서버가
     * "대기열에 없음"(QUEUE_001)으로 답하고, 키가 틀리거나 닫힌 큐면 게이트웨이가 401/403 으로 막아요.
     */
    @Override
    public void verify() {
        try {
            retrieveQueueRank(UUID.randomUUID());
        } catch (FQSNotInQueueException expected) {
            // 키가 맞고 큐가 살아 있어요.
        } catch (FQSAuthException e) {
            throw new FQSAuthException(e.getStatusCode(), e.getErrorCode(),
                    "Invalid secretKey or queueId: the key was not issued for queue " + queueId
                            + ", or the queue is closed (" + e.getMessage() + ")");
        }
    }

    private <T> T call(String path, String method, TypeReference<ResponseBody<T>> type) {
        return responses.handle(http.send(baseUrl + path, method, secretKey), type);
    }

    @Override
    public String toString() {
        // secretKey 는 로그에 남지 않게 빼요.
        return "FQSSdk{queueId=" + queueId + ", url=" + baseUrl + '}';
    }
}

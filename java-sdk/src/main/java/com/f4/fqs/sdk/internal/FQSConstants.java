package com.f4.fqs.sdk.internal;

import java.time.Duration;

/** SDK 내부 상수예요. 공개 API 가 아니라서 버전 사이에 바뀔 수 있어요. */
public final class FQSConstants {

    private FQSConstants() {
    }

    public static final String SECRET_KEY_HEADER = "X-Secret-Key";

    // 서버 주소를 따로 주지 않으면 쓰는 기본값이에요 (로컬 개발용).
    public static final String DEFAULT_SERVER_URL = "http://localhost:19091";
    public static final String SERVER_URL_PROPERTY = "fqs.server-url";
    public static final String SERVER_URL_ENV = "FQS_SERVER_URL";

    // 타임아웃 기본값. FQS 가 느려져도 고객 서비스의 스레드가 무한정 묶이지 않게 해요.
    public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(3);
    public static final Duration DEFAULT_REQUEST_TIMEOUT = Duration.ofSeconds(5);

    static final String CONTENT_TYPE = "Content-Type";
    static final String APPLICATION_JSON = "application/json";

    // ENDPOINT: {serverUrl}/{queueId}/queue/{add|consume|ranks}
    static final String QUEUE_PATH = "queue";
    static final String ENQUEUE_PATH = "/add";
    static final String DEQUEUE_PATH = "/consume";
    static final String RANK_PATH = "/ranks";

    static final String POST = "POST";
    static final String GET = "GET";

    static final String SIZE = "size";
    static final String IDENTIFIER = "identifier";
}

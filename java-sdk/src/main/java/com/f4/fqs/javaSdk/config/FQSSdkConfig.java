package com.f4.fqs.javaSdk.config;

import com.f4.fqs.javaSdk.exception.FQSException;
import com.f4.fqs.javaSdk.response.ResponseBody;
import com.f4.fqs.javaSdk.utils.FQSHttpClient;
import com.f4.fqs.javaSdk.utils.ResponseHandler;
import com.f4.fqs.javaSdk.utils.UrlBuilder;
import com.fasterxml.jackson.core.type.TypeReference;

import java.time.Duration;
import java.util.UUID;

import static com.f4.fqs.javaSdk.constants.FQSConstants.*;

public class FQSSdkConfig {

    private static FQSSdkConfig instance;

    private final FQSHttpClient httpClient;
    private final String serverUrl;
    private final String endpointUrl;
    private final String secretKey;
    private final long queueId;

    FQSSdkConfig(String serverUrl, String secretKey, long queueId, Duration connectTimeout, Duration requestTimeout) {
        this.serverUrl = stripTrailingSlash(require(serverUrl, "serverUrl"));
        this.secretKey = require(secretKey, "secretKey");
        this.queueId = requirePositive(queueId);
        this.httpClient = new FQSHttpClient(connectTimeout, requestTimeout);
        this.endpointUrl = initializeEndpointUrl();
    }

    /**
     * 서버 주소는 시스템 프로퍼티 {@code fqs.server-url}, 환경변수 {@code FQS_SERVER_URL}, 기본값(localhost) 순서로 정해요.
     */
    public static synchronized FQSSdkConfig getInstance(String secretKey, long queueId) {
        return getInstance(resolveServerUrl(), secretKey, queueId);
    }

    public static synchronized FQSSdkConfig getInstance(String serverUrl, String secretKey, long queueId) {
        return getInstance(serverUrl, secretKey, queueId, DEFAULT_CONNECT_TIMEOUT, DEFAULT_REQUEST_TIMEOUT);
    }

    public static synchronized FQSSdkConfig getInstance(String serverUrl, String secretKey, long queueId,
                                                        Duration connectTimeout, Duration requestTimeout) {
        if (instance == null) {
            instance = new FQSSdkConfig(serverUrl, secretKey, queueId, connectTimeout, requestTimeout);
        }
        return instance;
    }

    static String resolveServerUrl() {
        String fromProperty = System.getProperty(SERVER_URL_PROPERTY);
        if (fromProperty != null && !fromProperty.isBlank()) return fromProperty;
        String fromEnv = System.getenv(SERVER_URL_ENV);
        if (fromEnv != null && !fromEnv.isBlank()) return fromEnv;
        return DEFAULT_SERVER_URL;
    }

    /**
     * 시작할 때 secretKey 가 이 큐에 발급된 키인지 확인해요. 키가 틀리면 첫 호출이 아니라 시작에서 실패해요.
     * <p>
     * 따로 검증 API 를 두지 않고, 없는 대기표로 순번을 물어봐요. 게이트웨이가 키를 통과시키면 큐 서버가
     * "대기열에 없음"(QUEUE_001)으로 답하고, 키가 틀리거나 닫힌 큐면 게이트웨이가 401/403 으로 막아요.
     */
    private String initializeEndpointUrl() {
        String endpointUrl = UrlBuilder.builder(serverUrl)
                .path(String.valueOf(queueId))
                .path(QUEUE_MANAGE_ENDPOINT)
                .build();
        String probe = UrlBuilder.builder(endpointUrl + RETRIEVE_QUEUE_ENDPOINT)
                .param(IDENTIFIER, UUID.randomUUID().toString())
                .build();
        try {
            new ResponseHandler().handleResponse(httpClient.sendHttpRequest(probe, GET, null, secretKey),
                    new TypeReference<ResponseBody<Long>>() {
                    });
        } catch (FQSException e) {
            if (NOT_IN_QUEUE_ERROR.equals(e.getErrorCode())) {
                return endpointUrl;
            }
            if (e.getStatusCode() == 401 || e.getStatusCode() == 403) {
                throw new FQSException(e.getStatusCode(), "Invalid secretKey or queueId: the key was not issued for queue "
                        + queueId + ", or the queue is closed");
            }
            throw e;
        }
        return endpointUrl;
    }

    private static long requirePositive(long queueId) {
        if (queueId <= 0) {
            throw new FQSException("queueId must be positive");
        }
        return queueId;
    }

    private static String require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new FQSException(name + " must not be blank");
        }
        return value;
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public FQSHttpClient getHttpClient() {
        return httpClient;
    }

    public String getServerUrl() {
        return serverUrl;
    }

    public String getEndpointUrl() {
        return endpointUrl;
    }

    public long getQueueId() {
        return queueId;
    }

    public String getSecretKey() {
        return secretKey;
    }
}

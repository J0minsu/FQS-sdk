package com.f4.fqs.javaSdk.config;

import com.f4.fqs.javaSdk.exception.FQSException;
import com.f4.fqs.javaSdk.response.ResponseBody;
import com.f4.fqs.javaSdk.utils.FQSHttpClient;
import com.f4.fqs.javaSdk.utils.ResponseHandler;
import com.f4.fqs.javaSdk.utils.UrlBuilder;
import com.fasterxml.jackson.core.type.TypeReference;

import java.time.Duration;

import static com.f4.fqs.javaSdk.constants.FQSConstants.*;

public class FQSSdkConfig {

    private static FQSSdkConfig instance;

    private final FQSHttpClient httpClient;
    private final String serverUrl;
    private final String endpointUrl;
    private final String secretKey;
    private final String queueName;

    FQSSdkConfig(String serverUrl, String secretKey, String queueName, Duration connectTimeout, Duration requestTimeout) {
        this.serverUrl = stripTrailingSlash(require(serverUrl, "serverUrl"));
        this.secretKey = require(secretKey, "secretKey");
        this.queueName = require(queueName, "queueName");
        this.httpClient = new FQSHttpClient(connectTimeout, requestTimeout);
        this.endpointUrl = initializeEndpointUrl();
    }

    /**
     * 서버 주소는 시스템 프로퍼티 {@code fqs.server-url}, 환경변수 {@code FQS_SERVER_URL}, 기본값(localhost) 순서로 정해요.
     */
    public static synchronized FQSSdkConfig getInstance(String secretKey, String queueName) {
        return getInstance(resolveServerUrl(), secretKey, queueName);
    }

    public static synchronized FQSSdkConfig getInstance(String serverUrl, String secretKey, String queueName) {
        return getInstance(serverUrl, secretKey, queueName, DEFAULT_CONNECT_TIMEOUT, DEFAULT_REQUEST_TIMEOUT);
    }

    public static synchronized FQSSdkConfig getInstance(String serverUrl, String secretKey, String queueName,
                                                        Duration connectTimeout, Duration requestTimeout) {
        if (instance == null) {
            instance = new FQSSdkConfig(serverUrl, secretKey, queueName, connectTimeout, requestTimeout);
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
     * 시작할 때 secretKey 가 이 큐에 발급된 키인지 확인해요.
     * 예전에는 응답을 읽지 않아서 키가 틀려도 시작은 성공하고, 첫 호출에서야 실패했어요.
     */
    private String initializeEndpointUrl() {
        Boolean valid = new ResponseHandler()
                .handleResponse(httpClient.sendHttpRequest(createValidationUri(), GET, null, secretKey),
                        new TypeReference<ResponseBody<Boolean>>() {
                        })
                .getData();
        if (!Boolean.TRUE.equals(valid)) {
            throw new FQSException("Invalid secretKey or queueName: the key was not issued for queue '" + queueName + "'");
        }
        return UrlBuilder.builder(serverUrl)
                .path(queueName)
                .path(QUEUE_MANAGE_ENDPOINT)
                .build();
    }

    private String createValidationUri() {
        return UrlBuilder.builder(serverUrl + VALIDATE_ENDPOINT)
                .param(QUEUE_NAME, queueName)
                .build();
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

    public String getSecretKey() {
        return secretKey;
    }
}

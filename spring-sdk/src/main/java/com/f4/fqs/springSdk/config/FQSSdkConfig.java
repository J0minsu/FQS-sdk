package com.f4.fqs.springSdk.config;

import com.f4.fqs.springSdk.exception.FQSException;
import com.f4.fqs.springSdk.response.ResponseBody;
import com.f4.fqs.springSdk.utils.FQSHttpClient;
import com.f4.fqs.springSdk.utils.ResponseHandler;
import com.f4.fqs.springSdk.utils.UrlBuilder;
import com.fasterxml.jackson.core.type.TypeReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

import static com.f4.fqs.springSdk.constants.FQSConstants.*;

@EnableConfigurationProperties(FQSSdkProperties.class)
@Configuration
public class FQSSdkConfig {

    private static final Logger log = LoggerFactory.getLogger(FQSSdkConfig.class);

    private final FQSHttpClient httpClient;
    private final String serverUrl;
    private final String endpointUrl;
    private final String secretKey;
    private final long queueId;

    public FQSSdkConfig(FQSSdkProperties fqsSdkProperties) {
        this.serverUrl = stripTrailingSlash(require(fqsSdkProperties.getServerUrl(), "f4.fqs.server-url"));
        this.secretKey = require(fqsSdkProperties.getSecretKey(), "f4.fqs.secret-key");
        this.queueId = requirePositive(fqsSdkProperties.getQueueId());
        this.httpClient = new FQSHttpClient(fqsSdkProperties.getConnectTimeout(), fqsSdkProperties.getRequestTimeout());
        this.endpointUrl = initializeEndpointUrl();
    }

    /**
     * 시작할 때 secretKey 가 이 큐에 발급된 키인지 확인해요. 키가 틀리면 첫 호출이 아니라 애플리케이션 시작에서 실패해요.
     * <p>
     * 따로 검증 API 를 두지 않고, 없는 대기표로 순번을 물어봐요. 게이트웨이가 키를 통과시키면 큐 서버가
     * "대기열에 없음"(QUEUE_001)으로 답하고, 키가 틀리거나 닫힌 큐면 게이트웨이가 401/403 으로 막아요.
     */
    private String initializeEndpointUrl() {
        log.info("FQS Library Enable (server: {}, queueId: {})", serverUrl, queueId);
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

    private static long requirePositive(Long queueId) {
        if (queueId == null || queueId <= 0) {
            throw new FQSException("f4.fqs.queue-id must be a positive number");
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

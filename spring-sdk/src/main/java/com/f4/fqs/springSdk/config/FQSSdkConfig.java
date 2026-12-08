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

import static com.f4.fqs.springSdk.constants.FQSConstants.*;

@EnableConfigurationProperties(FQSSdkProperties.class)
@Configuration
public class FQSSdkConfig {

    private static final Logger log = LoggerFactory.getLogger(FQSSdkConfig.class);

    private final FQSSdkProperties fqsSdkProperties;
    private final FQSHttpClient httpClient;
    private final String serverUrl;
    private final String endpointUrl;
    private final String secretKey;

    public FQSSdkConfig(FQSSdkProperties fqsSdkProperties) {
        this.fqsSdkProperties = fqsSdkProperties;
        this.serverUrl = stripTrailingSlash(require(fqsSdkProperties.getServerUrl(), "f4.fqs.server-url"));
        this.secretKey = require(fqsSdkProperties.getSecretKey(), "f4.fqs.secret-key");
        require(fqsSdkProperties.getQueueName(), "f4.fqs.queue-name");
        this.httpClient = new FQSHttpClient(fqsSdkProperties.getConnectTimeout(), fqsSdkProperties.getRequestTimeout());
        this.endpointUrl = initializeEndpointUrl();
    }

    /**
     * 시작할 때 secretKey 가 이 큐에 발급된 키인지 확인해요.
     * 예전에는 응답을 읽지 않아서 키가 틀려도 시작은 성공하고, 첫 호출에서야 실패했어요.
     */
    private String initializeEndpointUrl() {
        log.info("FQS Library Enable (server: {})", serverUrl);
        Boolean valid = new ResponseHandler()
                .handleResponse(httpClient.sendHttpRequest(createValidationUri(), GET, null, secretKey),
                        new TypeReference<ResponseBody<Boolean>>() {
                        })
                .getData();
        if (!Boolean.TRUE.equals(valid)) {
            throw new FQSException("Invalid secretKey or queueName: the key was not issued for queue '"
                    + fqsSdkProperties.getQueueName() + "'");
        }
        String url = UrlBuilder.builder(serverUrl)
                .path(fqsSdkProperties.getQueueName())
                .path(QUEUE_MANAGE_ENDPOINT)
                .build();
        log.info("endpoint url : {}", url);
        return url;
    }

    private String createValidationUri() {
        return UrlBuilder.builder(serverUrl + VALIDATE_ENDPOINT)
                .param(QUEUE_NAME, fqsSdkProperties.getQueueName())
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

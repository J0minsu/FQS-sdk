package com.f4.fqs.springSdk.config;

import org.slf4j.event.Level;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

import static com.f4.fqs.springSdk.constants.FQSConstants.*;

@ConfigurationProperties(prefix = "f4.fqs")
public class FQSSdkProperties {

    /** FQS 게이트웨이 주소. 예: https://fqs.example.com */
    private String serverUrl = DEFAULT_SERVER_URL;
    private String secretKey;
    private String queueName;
    /** 연결 타임아웃 (기본 3초) */
    private Duration connectTimeout = DEFAULT_CONNECT_TIMEOUT;
    /** 요청 하나의 응답 타임아웃 (기본 5초) */
    private Duration requestTimeout = DEFAULT_REQUEST_TIMEOUT;
    private Level level = Level.WARN;

    public String getServerUrl() {
        return serverUrl;
    }

    public void setServerUrl(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    public String getQueueName() {
        return queueName;
    }

    public void setQueueName(String queueName) {
        this.queueName = queueName;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getRequestTimeout() {
        return requestTimeout;
    }

    public void setRequestTimeout(Duration requestTimeout) {
        this.requestTimeout = requestTimeout;
    }

    public Level getLevel() {
        return level;
    }

    public void setLevel(Level level) {
        this.level = level;
    }
}

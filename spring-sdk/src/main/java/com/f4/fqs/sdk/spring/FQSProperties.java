package com.f4.fqs.sdk.spring;

import com.f4.fqs.sdk.StartupCheck;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code f4.fqs.*} 설정.
 *
 * <pre>
 * f4:
 *   fqs:
 *     server-url: https://fqs.example.com
 *     # 큐가 하나면: FQSSdk 빈이 바로 생겨요
 *     queue-id: 42
 *     secret-key: ${FQS_SECRET_KEY}
 *     # 큐가 여러 개면: FQSQueues.get("concert") 로 꺼내요
 *     queues:
 *       concert:
 *         queue-id: 42
 *         secret-key: ${FQS_CONCERT_KEY}
 *       sports:
 *         queue-id: 43
 *         secret-key: ${FQS_SPORTS_KEY}
 * </pre>
 */
@ConfigurationProperties(prefix = "f4.fqs")
public class FQSProperties {

    /** FQS 게이트웨이 주소. 예: https://fqs.example.com (기본값은 로컬 개발용 http://localhost:19091). */
    private String serverUrl = "http://localhost:19091";
    /** 연결 타임아웃. */
    private Duration connectTimeout = Duration.ofSeconds(3);
    /** 요청 하나의 응답 타임아웃. */
    private Duration requestTimeout = Duration.ofSeconds(5);
    /** 시작할 때 키를 확인하는 방식. 기본은 틀린 키만 기동 실패, FQS 에 닿지 않으면 경고만. */
    private StartupCheck startupCheck = StartupCheck.FAIL_ON_INVALID_KEY;

    /** 큐가 하나일 때 쓰는 단축 설정. 큐 생성 응답의 queueId. 설정하면 FQSSdk 빈이 생겨요. */
    private Long queueId;
    /** 큐가 하나일 때 쓰는 단축 설정. 큐를 만들 때 발급된 키. 환경변수로 주입하고 커밋하지 마세요. */
    private String secretKey;

    /** 이름 붙인 큐 목록. FQSQueues.get(이름) 으로 꺼내요. */
    private Map<String, Queue> queues = new LinkedHashMap<>();

    public static class Queue {
        /** 큐 생성 응답의 queueId. */
        private Long queueId;
        /** 큐를 만들 때 발급된 키. */
        private String secretKey;

        public Long getQueueId() {
            return queueId;
        }

        public void setQueueId(Long queueId) {
            this.queueId = queueId;
        }

        public String getSecretKey() {
            return secretKey;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }
    }

    public String getServerUrl() {
        return serverUrl;
    }

    public void setServerUrl(String serverUrl) {
        this.serverUrl = serverUrl;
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

    public StartupCheck getStartupCheck() {
        return startupCheck;
    }

    public void setStartupCheck(StartupCheck startupCheck) {
        this.startupCheck = startupCheck;
    }

    public Long getQueueId() {
        return queueId;
    }

    public void setQueueId(Long queueId) {
        this.queueId = queueId;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public Map<String, Queue> getQueues() {
        return queues;
    }

    public void setQueues(Map<String, Queue> queues) {
        this.queues = queues;
    }
}

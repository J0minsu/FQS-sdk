package com.f4.fqs.sdk;

import com.f4.fqs.sdk.exception.FQSAuthException;
import com.f4.fqs.sdk.exception.FQSException;
import com.f4.fqs.sdk.internal.FQSHttpClient;
import com.f4.fqs.sdk.internal.FQSSdkImpl;

import java.time.Duration;
import java.util.Objects;

import static com.f4.fqs.sdk.internal.FQSConstants.*;

/**
 * FQS 서버 하나에 대한 연결 설정이에요. 큐마다 {@link #queue(long, String)} 로 {@link FQSSdk} 를 받아 써요.
 *
 * <pre>{@code
 * FQSClient client = FQSClient.builder()
 *         .serverUrl("https://fqs.example.com")
 *         .build();
 *
 * FQSSdk concert = client.queue(42L, System.getenv("FQS_CONCERT_KEY"));
 * FQSSdk sports  = client.queue(43L, System.getenv("FQS_SPORTS_KEY"));
 * }</pre>
 *
 * 한 JVM 에 여러 개를 만들어도 돼요 (예전의 전역 싱글턴은 없어졌어요). 다만 HTTP 커넥션 풀을 클라이언트마다 하나씩 가지므로
 * 서버가 같으면 클라이언트 하나를 공유하는 게 좋아요. 스레드 안전해요.
 */
public final class FQSClient {

    private static final System.Logger log = System.getLogger(FQSClient.class.getName());

    private final String serverUrl;
    private final FQSHttpClient http;
    private final StartupCheck startupCheck;

    private FQSClient(Builder builder) {
        this.serverUrl = stripTrailingSlash(requireText(builder.serverUrl != null ? builder.serverUrl : resolveServerUrl(), "serverUrl"));
        this.http = new FQSHttpClient(requirePositive(builder.connectTimeout, "connectTimeout"),
                requirePositive(builder.requestTimeout, "requestTimeout"));
        this.startupCheck = Objects.requireNonNull(builder.startupCheck, "startupCheck");
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * 큐 하나에 대한 핸들을 만들어요. {@link StartupCheck} 설정에 따라 여기서 FQS 에 키를 확인해요 (기본: 틀린 키만 실패).
     *
     * @param queueId   큐 생성 응답의 queueId.
     * @param secretKey 큐를 만들 때 한 번 발급된 키. 코드나 설정 파일에 커밋하지 말고 환경변수 등으로 주입하세요.
     * @throws IllegalArgumentException queueId 가 0 이하이거나 secretKey 가 비었으면.
     * @throws FQSAuthException         {@link StartupCheck#FAIL_ON_INVALID_KEY} 에서 키가 틀렸으면.
     */
    public FQSSdk queue(long queueId, String secretKey) {
        if (queueId <= 0) {
            throw new IllegalArgumentException("queueId must be positive: " + queueId);
        }
        FQSSdk sdk = new FQSSdkImpl(http, serverUrl, queueId, requireText(secretKey, "secretKey"));
        check(sdk);
        return sdk;
    }

    private void check(FQSSdk sdk) {
        if (startupCheck == StartupCheck.OFF) {
            return;
        }
        try {
            sdk.verify();
            log.log(System.Logger.Level.INFO, "FQS queue {0} is ready (server: {1})", sdk.queueId(), serverUrl);
        } catch (FQSAuthException e) {
            if (startupCheck == StartupCheck.FAIL_ON_INVALID_KEY) {
                throw e;
            }
            warn(sdk, e);
        } catch (FQSException e) {
            warn(sdk, e);
        }
    }

    private void warn(FQSSdk sdk, FQSException e) {
        log.log(System.Logger.Level.WARNING,
                "Could not verify FQS queue {0} at startup (server: {1}). Starting anyway; queue calls will fail until FQS is reachable: {2}",
                sdk.queueId(), serverUrl, e.getMessage());
    }

    public String serverUrl() {
        return serverUrl;
    }

    public StartupCheck startupCheck() {
        return startupCheck;
    }

    /** 서버 주소를 주지 않으면 시스템 프로퍼티 {@code fqs.server-url}, 환경변수 {@code FQS_SERVER_URL}, 기본값(localhost) 순서로 정해요. */
    static String resolveServerUrl() {
        String fromProperty = System.getProperty(SERVER_URL_PROPERTY);
        if (fromProperty != null && !fromProperty.isBlank()) return fromProperty;
        String fromEnv = System.getenv(SERVER_URL_ENV);
        if (fromEnv != null && !fromEnv.isBlank()) return fromEnv;
        return DEFAULT_SERVER_URL;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private static Duration requirePositive(Duration value, String name) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public static final class Builder {

        private String serverUrl;
        private Duration connectTimeout = DEFAULT_CONNECT_TIMEOUT;
        private Duration requestTimeout = DEFAULT_REQUEST_TIMEOUT;
        private StartupCheck startupCheck = StartupCheck.FAIL_ON_INVALID_KEY;

        private Builder() {
        }

        /** FQS 게이트웨이 주소. 예: {@code https://fqs.example.com}. 생략하면 {@link FQSClient#resolveServerUrl()} 규칙을 따라요. */
        public Builder serverUrl(String serverUrl) {
            this.serverUrl = serverUrl;
            return this;
        }

        /** 연결 타임아웃 (기본 3초). */
        public Builder connectTimeout(Duration connectTimeout) {
            this.connectTimeout = connectTimeout;
            return this;
        }

        /** 요청 하나의 응답 타임아웃 (기본 5초). */
        public Builder requestTimeout(Duration requestTimeout) {
            this.requestTimeout = requestTimeout;
            return this;
        }

        /** 큐 핸들을 만들 때 키를 확인하는 방식 (기본 {@link StartupCheck#FAIL_ON_INVALID_KEY}). */
        public Builder startupCheck(StartupCheck startupCheck) {
            this.startupCheck = startupCheck;
            return this;
        }

        public FQSClient build() {
            return new FQSClient(this);
        }
    }
}

package com.f4.fqs.sdk.internal;

import com.f4.fqs.sdk.exception.FQSException;
import com.f4.fqs.sdk.exception.FQSUnavailableException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

import static com.f4.fqs.sdk.internal.FQSConstants.*;

/**
 * JDK {@link HttpClient} 를 감싼 얇은 클라이언트. 스레드 안전하고 커넥션 풀을 내부에 가지고 있어서,
 * 큐가 여러 개여도 {@code FQSClient} 하나당 하나만 만들어 같이 써요.
 */
public final class FQSHttpClient {

    private final HttpClient client;
    private final Duration requestTimeout;

    public FQSHttpClient(Duration connectTimeout, Duration requestTimeout) {
        this.client = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();
        this.requestTimeout = requestTimeout;
    }

    HttpResponse<String> send(String url, String method, String secretKey) {
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(requestTimeout)
                .header(SECRET_KEY_HEADER, secretKey);

        switch (method) {
            case POST -> request.header(CONTENT_TYPE, APPLICATION_JSON).POST(HttpRequest.BodyPublishers.ofString("{}"));
            case GET -> request.GET();
            default -> throw new IllegalArgumentException("Unsupported HTTP method: " + method);
        }

        try {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            // 연결 타임아웃(HttpConnectTimeoutException)도 이 타입의 하위 타입이에요.
            throw new FQSUnavailableException("FQS did not respond within the timeout: " + url, e);
        } catch (IOException e) {
            throw new FQSUnavailableException("Could not reach FQS (" + url + "): " + e, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FQSException("HTTP request interrupted: " + url, e);
        }
    }
}

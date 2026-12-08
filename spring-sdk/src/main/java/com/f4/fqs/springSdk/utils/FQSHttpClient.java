package com.f4.fqs.springSdk.utils;

import com.f4.fqs.springSdk.exception.FQSException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

import static com.f4.fqs.springSdk.constants.FQSConstants.*;

public class FQSHttpClient {

    private final HttpClient client;
    private final Duration requestTimeout;

    public FQSHttpClient() {
        this(DEFAULT_CONNECT_TIMEOUT, DEFAULT_REQUEST_TIMEOUT);
    }

    public FQSHttpClient(Duration connectTimeout, Duration requestTimeout) {
        this.client = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .build();
        this.requestTimeout = requestTimeout;
    }

    public HttpResponse<String> sendHttpRequest(String url, String method, String requestBody, String secretKey) {
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(requestTimeout)
                .header(SECRET_KEY, secretKey);

        switch (method.toUpperCase()) {
            case POST:
                requestBuilder
                        .header(CONTENT_TYPE, APPLICATION_JSON)
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody != null ? requestBody : "{}"));
                break;
            case GET:
                requestBuilder.GET();
                break;
            default:
                throw new FQSException("Unsupported HTTP method: " + method);
        }

        try {
            return client.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new FQSException("FQS did not respond within the timeout: " + url, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FQSException("HTTP request interrupted: " + url, e);
        } catch (Exception e) {
            throw new FQSException("HTTP request failed: " + e.getMessage(), e);
        }
    }
}

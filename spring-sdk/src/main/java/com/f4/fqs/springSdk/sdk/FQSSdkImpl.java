package com.f4.fqs.springSdk.sdk;

import com.f4.fqs.springSdk.config.FQSSdkConfig;
import com.f4.fqs.springSdk.utils.ResponseHandler;
import com.f4.fqs.springSdk.response.QueueRank;
import com.f4.fqs.springSdk.response.SuccessResponseBody;
import com.f4.fqs.springSdk.utils.UrlBuilder;
import com.f4.fqs.springSdk.utils.FQSHttpClient;
import com.fasterxml.jackson.core.type.TypeReference;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static com.f4.fqs.springSdk.constants.FQSConstants.*;

public class FQSSdkImpl implements FQSSdk {

    private final FQSSdkConfig fqsSdkConfig;
    private final ResponseHandler responseHandler;
    private final FQSHttpClient fqsHttpClient;

    public FQSSdkImpl(FQSSdkConfig fqsSdkConfig) {
        this.fqsSdkConfig = fqsSdkConfig;
        this.responseHandler = new ResponseHandler();
        this.fqsHttpClient = fqsSdkConfig.getHttpClient();
    }

    @Override
    public String enqueue() {
        HttpResponse<String> responseBody = sendRequestWithResponse(ENQUEUE_ENDPOINT, POST, null);
        SuccessResponseBody<String> successResponse =
                responseHandler.handleResponse(responseBody, new TypeReference<>() {
                });
        return successResponse.getData();
    }

    @Override
    public List<String> dequeue(Integer size) {
        // size 를 비우면 서버 기본값(1명)을 써요.
        UrlBuilder builder = UrlBuilder.builder(DEQUEUE_ENDPOINT);
        if (size != null) {
            builder.param(SIZE, size.toString());
        }
        String url = builder.build();

        HttpResponse<String> responseBody = sendRequestWithResponse(url, POST, null);
        SuccessResponseBody<List<String>> successResponse =
                responseHandler.handleResponse(responseBody, new TypeReference<>() {
                });
        return successResponse.getData();
    }

    @Override
    public QueueRank retrieveQueueRank(UUID identifier) {
        String url = UrlBuilder.builder(RETRIEVE_QUEUE_ENDPOINT)
                .param(IDENTIFIER, identifier.toString())
                .build();

        HttpResponse<String> responseBody = sendRequestWithResponse(url, GET, null);
        SuccessResponseBody<QueueRank> successResponse =
                responseHandler.handleResponse(responseBody, new TypeReference<>() {
                });
        return successResponse.getData();
    }

    @Override
    public QueueRank awaitAdmission(UUID identifier, Duration timeout, Consumer<QueueRank> onUpdate) {
        return AdmissionPoller.real(() -> retrieveQueueRank(identifier)).await(timeout, onUpdate);
    }

    private HttpResponse<String> sendRequestWithResponse(String path, String method, String requestBody) {
        return fqsHttpClient
                .sendHttpRequest(fqsSdkConfig.getEndpointUrl() + path, method, requestBody, fqsSdkConfig.getSecretKey());
    }
}

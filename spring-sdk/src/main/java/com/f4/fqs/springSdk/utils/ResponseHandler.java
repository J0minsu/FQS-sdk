package com.f4.fqs.springSdk.utils;

import com.f4.fqs.springSdk.exception.FQSException;
import com.f4.fqs.springSdk.exception.FQSExceptions;
import com.f4.fqs.springSdk.response.FailedResponseBody;
import com.f4.fqs.springSdk.response.ResponseBody;
import com.f4.fqs.springSdk.response.SuccessResponseBody;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;

public class ResponseHandler {

    private final ObjectMapper objectMapper;

    public ResponseHandler() {
        // 서버가 응답에 필드를 더해도(예: 예상 대기 시간) 예전 SDK 가 깨지지 않게 모르는 필드는 무시해요.
        this.objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    /**
     * HTTP 상태 코드부터 확인하고 본문을 해석해요.
     * 게이트웨이의 401, 403 은 본문이 없어서, 예전처럼 본문만 파싱하면 원인을 알 수 없는 파싱 예외가 났어요.
     */
    public <T> SuccessResponseBody<T> handleResponse(HttpResponse<String> response, TypeReference<ResponseBody<T>> typeReference) {
        int status = response.statusCode();
        String body = response.body();

        if (body == null || body.isBlank()) {
            if (status >= 200 && status < 300) {
                throw new FQSException(status, "FQS returned an empty response");
            }
            throw FQSExceptions.of(status, null, describeStatus(status));
        }

        JsonNode jsonNode = parseJson(status, body);
        ResponseBody<T> responseBodyObj = extractData(status, jsonNode, typeReference);
        if (responseBodyObj instanceof FailedResponseBody failedResponse) {
            throw FQSExceptions.of(status, failedResponse.getCode(),
                    "Error [" + failedResponse.getCode() + "]: " + failedResponse.getMsg());
        }
        if (status < 200 || status >= 300) {
            throw FQSExceptions.of(status, null, describeStatus(status));
        }
        return (SuccessResponseBody<T>) responseBodyObj;
    }

    /** 예전 시그니처 호환용이에요. 상태 코드를 알 수 없어서 200 으로 간주해요. */
    public <T> SuccessResponseBody<T> handleResponse(String responseBody, TypeReference<ResponseBody<T>> typeReference) {
        JsonNode jsonNode = parseJson(200, responseBody);
        ResponseBody<T> responseBodyObj = extractData(200, jsonNode, typeReference);
        if (responseBodyObj instanceof FailedResponseBody failedResponse) {
            throw new FQSException(200, failedResponse.getCode(),
                    "Error [" + failedResponse.getCode() + "]: " + failedResponse.getMsg(), null);
        }
        return (SuccessResponseBody<T>) responseBodyObj;
    }

    static String describeStatus(int status) {
        return switch (status) {
            case 401 -> "Unauthorized (401): the X-Secret-Key header is missing";
            case 403 -> "Forbidden (403): the secret key is not valid for this queue. Check secretKey and queueId (the queue may also be closed)";
            case 404 -> "Not found (404): check serverUrl and queueId";
            case 429 -> "Too many requests (429): the queue is full";
            default -> "FQS request failed with HTTP " + status;
        };
    }

    private JsonNode parseJson(int status, String responseBody) {
        try {
            return objectMapper.readTree(responseBody);
        } catch (Exception e) {
            throw new FQSException(status, "Failed to parse JSON: " + e.getMessage(), e);
        }
    }

    private <T> ResponseBody<T> extractData(int status, JsonNode jsonNode, TypeReference<ResponseBody<T>> typeReference) {
        try {
            return objectMapper.treeToValue(jsonNode, typeReference);
        } catch (Exception e) {
            throw new FQSException(status, "Failed to extract data: " + e.getMessage(), e);
        }
    }
}

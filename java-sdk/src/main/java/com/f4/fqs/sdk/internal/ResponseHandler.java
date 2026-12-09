package com.f4.fqs.sdk.internal;

import com.f4.fqs.sdk.exception.FQSException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;

/** 응답을 해석해요. {@link ObjectMapper} 는 설정이 끝나면 스레드 안전해서 하나를 같이 써요. */
final class ResponseHandler {

    private final ObjectMapper objectMapper = new ObjectMapper()
            // 서버가 응답에 필드를 더해도(예: 예상 대기 시간) 예전 SDK 가 깨지지 않게 모르는 필드는 무시해요.
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * HTTP 상태 코드부터 확인하고 본문을 해석해요. 게이트웨이 거절처럼 본문이 없거나 JSON 이 아닌 응답도
     * 상태 코드로 예외 타입을 정해요.
     */
    <T> T handle(HttpResponse<String> response, TypeReference<ResponseBody<T>> type) {
        int status = response.statusCode();
        String body = response.body();
        boolean ok = status >= 200 && status < 300;

        if (body == null || body.isBlank()) {
            if (ok) {
                throw new FQSException(status, null, "FQS returned an empty response");
            }
            throw ErrorMapper.map(status, null, ErrorMapper.describeStatus(status));
        }

        ResponseBody<T> parsed;
        try {
            parsed = objectMapper.readValue(body, type);
        } catch (Exception e) {
            if (!ok) {
                // 프록시나 로드밸런서가 HTML 에러 페이지를 준 경우 등. 상태 코드가 더 믿을 만해요.
                throw ErrorMapper.map(status, null, ErrorMapper.describeStatus(status));
            }
            throw new FQSException(status, null, "Failed to parse FQS response: " + e.getMessage(), e);
        }

        if (parsed instanceof FailedResponseBody failed) {
            throw ErrorMapper.map(status, failed.getCode(), "Error [" + failed.getCode() + "]: " + failed.getMsg());
        }
        if (!ok) {
            throw ErrorMapper.map(status, null, ErrorMapper.describeStatus(status));
        }
        return ((SuccessResponseBody<T>) parsed).getData();
    }
}

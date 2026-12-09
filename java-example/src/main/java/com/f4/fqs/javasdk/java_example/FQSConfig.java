package com.f4.fqs.javasdk.java_example;

import com.f4.fqs.sdk.FQSClient;
import com.f4.fqs.sdk.FQSSdk;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * java-sdk(코어)만 쓰는 예제예요. Spring Boot 를 쓴다면 spring-sdk 가 이 설정을 대신 만들어 줘요.
 * <p>
 * {@link FQSClient} 는 서버 연결 설정이고, 큐마다 {@code client.queue(queueId, secretKey)} 로 {@link FQSSdk} 를 받아요.
 * 큐가 여러 개면 같은 client 에서 여러 번 부르면 돼요.
 */
@Configuration
public class FQSConfig {

    @Bean
    public FQSClient fqsClient(@Value("${f4.fqs.server-url}") String serverUrl) {
        return FQSClient.builder()
                .serverUrl(serverUrl)
                .build();
    }

    @Bean
    public FQSSdk fqsSdk(FQSClient client,
                         @Value("${f4.fqs.queue-id}") long queueId,
                         @Value("${f4.fqs.secret-key}") String secretKey) {
        // 기본 설정이면 키가 틀렸을 때만 여기서 실패하고, FQS 가 내려가 있으면 경고만 남기고 계속해요.
        return client.queue(queueId, secretKey);
    }
}

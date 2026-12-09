package com.f4.fqs.sdk.spring;

import com.f4.fqs.sdk.FQSClient;
import com.f4.fqs.sdk.FQSSdk;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * spring-sdk 는 이 자동 구성 하나뿐이에요. 실제 동작은 전부 java-sdk(코어)에 있고, 여기서는 {@code f4.fqs.*} 설정을 읽어
 * 코어 객체를 빈으로 만들어 줘요.
 * <ul>
 *   <li>{@link FQSClient}: 항상. 고객이 직접 빈을 만들면 그걸 써요.</li>
 *   <li>{@link FQSQueues}: 항상. 설정된 큐가 없으면 비어 있어요.</li>
 *   <li>{@link FQSSdk}: {@code f4.fqs.queue-id} 를 설정했을 때만 (큐가 하나인 경우의 단축 설정).</li>
 * </ul>
 * 큐 핸들을 만들 때 {@code f4.fqs.startup-check} 에 따라 키를 확인해요. 기본값이면 FQS 가 내려가 있어도 앱은 떠요.
 */
@AutoConfiguration
@EnableConfigurationProperties(FQSProperties.class)
public class FQSAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public FQSClient fqsClient(FQSProperties properties) {
        return FQSClient.builder()
                .serverUrl(properties.getServerUrl())
                .connectTimeout(properties.getConnectTimeout())
                .requestTimeout(properties.getRequestTimeout())
                .startupCheck(properties.getStartupCheck())
                .build();
    }

    @Bean
    @ConditionalOnMissingBean
    public FQSQueues fqsQueues(FQSClient client, FQSProperties properties) {
        Map<String, FQSSdk> queues = new LinkedHashMap<>();
        if (properties.getQueueId() != null) {
            queues.put(FQSQueues.DEFAULT, client.queue(properties.getQueueId(), properties.getSecretKey()));
        }
        properties.getQueues().forEach((name, queue) -> {
            if (queue.getQueueId() == null) {
                throw new IllegalArgumentException("f4.fqs.queues." + name + ".queue-id must be set");
            }
            if (queues.containsKey(name)) {
                throw new IllegalArgumentException("f4.fqs.queues." + name + " conflicts with the single-queue shorthand (f4.fqs.queue-id)");
            }
            queues.put(name, client.queue(queue.getQueueId(), queue.getSecretKey()));
        });
        return new FQSQueues(queues);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "f4.fqs", name = "queue-id")
    public FQSSdk fqsSdk(FQSQueues queues) {
        return queues.get(FQSQueues.DEFAULT);
    }
}

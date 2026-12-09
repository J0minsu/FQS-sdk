package com.f4.fqs.springsdk.spring_example;

import com.f4.fqs.sdk.FQSSdk;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/** spring-sdk 자동 구성으로 FQSSdk 빈이 생기고, FQS 서버가 없어도 앱이 뜨는지 확인해요. */
@SpringBootTest(properties = {
        "f4.fqs.server-url=http://127.0.0.1:1",
        "FQS_SECRET_KEY=test-only-key"
})
class SpringExampleApplicationTests {

    @Autowired
    FQSSdk fqsSdk;

    @Test
    void FQS가_없어도_컨텍스트가_뜨고_SDK_빈이_생긴다() {
        assertThat(fqsSdk.queueId()).isEqualTo(1L);
    }
}

package com.f4.fqs.javasdk.java_example;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 빈 구성만 확인해요. SDK 빈은 만들 때 FQS 서버에 키 확인 요청을 보내서, 지연 초기화로 서버 없이도 돌게 해요.
 * (예전에는 FQS 서버가 떠 있지 않으면 항상 실패했어요)
 */
@SpringBootTest(properties = {
        "spring.main.lazy-initialization=true",
        "FQS_SECRET_KEY=test-only-key"
})
class JavaExampleApplicationTests {

	@Test
	void contextLoads() {
	}

}

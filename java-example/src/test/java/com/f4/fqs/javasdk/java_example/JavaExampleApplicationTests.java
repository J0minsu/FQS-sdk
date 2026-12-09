package com.f4.fqs.javasdk.java_example;

import com.f4.fqs.sdk.FQSSdk;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * FQS 서버가 없어도 앱이 뜨는지 확인해요. 아무도 듣지 않는 포트를 주면 시작 확인이 연결 실패로 끝나고,
 * 기본 설정(FAIL_ON_INVALID_KEY)은 경고만 남기고 계속해요. (예전에는 지연 초기화로 우회해야 했어요)
 */
@SpringBootTest(properties = {
        "f4.fqs.server-url=http://127.0.0.1:1",
        "FQS_SECRET_KEY=test-only-key"
})
class JavaExampleApplicationTests {

	@Autowired
	FQSSdk fqsSdk;

	@Test
	void FQS가_없어도_컨텍스트가_뜬다() {
		assertThat(fqsSdk.queueId()).isEqualTo(1L);
	}
}

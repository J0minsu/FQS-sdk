## 🐥 [FQS](https://github.com/J0minsu/FQS-flexible-queue-service) SDK
- FQS를 편리하게 사용하기 위한 SDK 입니다.
- Java-sdk는 Java 17 버전으로 작성되었습니다.
- Spring-sdk는 Java 17, Spring Boot 3.3.4 버전으로 작성되었습니다.
- SDK 자체에서 외부 의존성에 대해 격리하고자 최대한 적은 의존성으로 구현되었습니다.
- 이 프로젝트는 kimgunwooo님과 F4 팀이 함께 만든 팀 프로젝트([원본 레포](https://github.com/kimgunwooo/FQS-sdk))에서 출발했고, 지금은 J0minsu가 이어서 개인적으로 개선하고 있습니다.

## 🏃‍♂️‍➡️ 시작하기
- 먼저 FQS 서비스를 통해서 대기열을 생성합니다.
- 생성된 대기열의 queueId와 발급받은 SecretKey를 자신의 로컬에 저장합니다. 절대 외부로 노출되면 안됩니다!

```gradle
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

dependencies {
    // Spring Boot 앱: spring-sdk (java-sdk 가 같이 들어와요)
    implementation 'com.github.J0minsu.FQS-sdk:spring-sdk:${version}'
    // 순수 Java 앱: java-sdk 만
    // implementation 'com.github.J0minsu.FQS-sdk:java-sdk:${version}'
    ...
}
```
- 다음과 같은 `build.gradle` 설정을 통해 해당 SDK를 사용할 수 있습니다.
- ${version} 자리에는 [J0minsu/FQS-sdk](https://github.com/J0minsu/FQS-sdk/tags)의 태그(또는 커밋 해시, `master-SNAPSHOT`)를 넣어 주세요!
- Jitpack 기반으로 배포되었기에 `maven { url 'https://jitpack.io' }` 과정이 꼭 필요합니다.

### 구조
- `java-sdk` 가 코어예요. 모든 기능이 여기 있고, 의존성은 Jackson 하나예요.
- `spring-sdk` 는 `java-sdk` 위의 얇은 Spring Boot 자동 구성이에요. `f4.fqs.*` 설정을 읽어 빈을 만들어 줘요. `spring-sdk` 를 추가하면 `java-sdk` 가 같이 들어오기 때문에, 아래 클래스는 두 모듈에서 똑같아요.

### Java-SDK
```java
FQSClient client = FQSClient.builder()
        .serverUrl("https://fqs.example.com")   // 또는 시스템 프로퍼티 fqs.server-url / 환경변수 FQS_SERVER_URL
        // .connectTimeout(Duration.ofSeconds(3)) // 선택 (기본 3초)
        // .requestTimeout(Duration.ofSeconds(5)) // 선택 (기본 5초)
        // .startupCheck(StartupCheck.WARN)       // 선택 (기본 FAIL_ON_INVALID_KEY)
        .build();

// 큐마다 FQSSdk 하나. 한 JVM 에서 여러 큐를 써도 되고, 서버가 같으면 FQSClient 하나를 같이 써요.
FQSSdk concert = client.queue(42L, System.getenv("FQS_CONCERT_KEY"));
FQSSdk sports  = client.queue(43L, System.getenv("FQS_SPORTS_KEY"));
```
- `FQSClient` 와 `FQSSdk` 는 스레드 안전해요. 한 번 만들어 빈으로 등록해 쓰세요 (`java-example` 참고).
- secretKey 는 절대 커밋하지 말고 환경변수나 시크릿 저장소로 주입하세요.

### Spring-SDK
> application.yml
```yaml
f4:
  fqs:
    server-url: ${FQS_SERVER_URL}   # FQS 게이트웨이 주소 (기본: http://localhost:19091)
    # connect-timeout: 3s           # 선택
    # request-timeout: 5s           # 선택
    # startup-check: fail-on-invalid-key   # off | warn | fail-on-invalid-key (기본)

    # 큐가 하나면: FQSSdk 빈이 생겨요
    queue-id: ${QUEUE_ID}
    secret-key: ${SECRET_KEY}

    # 큐가 여러 개면: FQSQueues 를 주입받아 queues.get("concert")
    queues:
      concert:
        queue-id: 42
        secret-key: ${FQS_CONCERT_KEY}
      sports:
        queue-id: 43
        secret-key: ${FQS_SPORTS_KEY}
```
- 만들어지는 빈: `FQSClient`(항상), `FQSQueues`(항상, 단축 설정의 큐는 `default` 라는 이름), `FQSSdk`(`f4.fqs.queue-id` 를 설정했을 때).
- 클라이언트 설정을 바꾸고 싶으면 `FQSClient` 빈을 직접 정의하면 그걸 써요.

### 시작 확인: FQS 가 내려가 있어도 앱은 떠요
큐 핸들을 만들 때 SDK 가 FQS 에 키가 맞는지 물어봐요. 실패했을 때 어떻게 할지는 `startupCheck` 로 정해요.

| 모드 | 키가 틀림 / 닫힌 큐 (401, 403) | FQS 에 닿지 않음, 그 밖의 오류 |
| --- | --- | --- |
| `FAIL_ON_INVALID_KEY` (기본) | 기동 실패 | 경고 로그 후 기동 |
| `WARN` | 경고 로그 후 기동 | 경고 로그 후 기동 |
| `OFF` | 요청 안 함 | 요청 안 함 |

- 틀린 키는 설정 버그라서 일찍 터뜨려요. FQS 장애 때문에 고객 서비스까지 죽을 이유는 없어서, 이때는 대기열 호출만 `FQSUnavailableException` 으로 실패하고 FQS 가 돌아오면 그대로 동작해요.
- 큐가 닫힌 뒤에 앱을 재시작하면 `FAIL_ON_INVALID_KEY` 에서 실패해요. 끝난 큐의 설정은 지우거나 `WARN` 을 쓰세요.
- 같은 확인을 `sdk.verify()` 로 언제든 할 수 있어요 (예: 헬스 체크).

### Example Code
```java
@Service
public class FQSSdkExample {

    private final FQSSdk fqsSdk;

    public String addItemToQueue() {
        return fqsSdk.enqueue();               // 대기표 식별자(UUID)
    }

    public List<String> consumeItemsFromQueue(Integer size) {
        return fqsSdk.dequeue(size);           // 앞에서부터 size 명 입장 (null 이면 서버 기본값 1명)
    }

    public QueueRank getQueueRank(UUID identifier) {
        return fqsSdk.retrieveQueueRank(identifier);
    }
}
```

### 입장 기다리기
- `retrieveQueueRank` 는 `QueueRank{status, rank, pollAfterSeconds}` 를 돌려줘요. `status` 는 `WAITING` 또는 `ADMITTED`, `rank` 는 내 앞에 있는 사람 수, `pollAfterSeconds` 는 다음 조회까지 기다릴 시간이에요 (앞쪽 2초, 1,000명까지 5초, 그 뒤 10초).
- `awaitAdmission(identifier, timeout[, onUpdate])` 이 `pollAfterSeconds` 를 따라 대신 물어봐요.
  - 호출한 스레드를 막으니 요청 처리 스레드가 아니라 작업 스레드에서 부르세요.
  - 일시적인 실패(FQS 에 닿지 않음, 대기열 붐빔)로는 기다림이 끝나지 않아요. 1초, 2초, 4초 ... 최대 10초 간격으로 시간 안에서 다시 물어요.
  - 기다려도 나아지지 않는 실패(틀린 키, 닫힌 큐, 대기열에 없는 대기표)는 바로 던져요.
  - 시간이 지나면 `FQSAdmissionTimeoutException` 을 던져요 (사용자는 아직 줄에 있어요). `getLastRank()` 에 마지막 순번, `getCause()` 에 마지막 오류가 있어요.

### 에러 처리
모든 에러는 `FQSException` 이고 `getStatusCode()`, `getErrorCode()`, `isRetryable()` 을 가져요. 사유별로 처리하려면 하위 타입을 잡으세요.

| 예외 | 언제 | 재시도 |
| --- | --- | --- |
| `FQSUnavailableException` | FQS 에 닿지 않음: 연결 실패, 타임아웃, 5xx | 가능 |
| `FQSRateLimitedException` | 대기열이 가득 참, 요청이 너무 많음 (QUEUE_006, 429) | 가능 |
| `FQSAuthException` | secretKey 가 없거나 이 큐의 키가 아님, 또는 큐가 닫힘 (401, 403) | 불가 |
| `FQSQueueClosedException` | 큐가 없거나 끝났거나 지금은 받지 않음 (QUEUE_004, 005, 008) | 불가 |
| `FQSNotInQueueException` | 대기표가 대기열에 없음 (QUEUE_001) | 불가 |
| `FQSAdmissionTimeoutException` | `awaitAdmission` 시간 초과 | - |
| `FQSException` 그대로 | 그 밖 (잘못된 요청 QUEUE_002/007, 해석할 수 없는 응답) | 불가 |

- `enqueue`, `dequeue` 는 멱등하지 않아요. 타임아웃이 나도 서버에서는 처리됐을 수 있어서, 다시 보내면 대기표가 두 장 생기거나 두 번 입장 처리될 수 있어요. `retrieveQueueRank` 는 언제 다시 보내도 안전해요.
- 설정 값이 잘못되면(빈 서버 주소, 0 이하의 queueId, 빈 키) `IllegalArgumentException` 이에요.

## ❤️ 기여하기
- FQS-sdk에 기여하고 싶으신가요? 다음 단계를 따라주세요 :)

1. 이 리포지토리를 포크하세요.
2. 새로운 브랜치를 생성하세요:
  ```bash
  git checkout -b release/{version} + option
  ```
3. 변경 사항을 커밋하세요:
  ```bash
  git commit -m "Add some feature"
  ```
4. 브랜치에 푸시하세요:
  ```bash
  git push origin release/{version} + option
  ```
5. 풀 리퀘스트를 생성하세요.

- 담당자들이 해당 PR을 확인한 후, 리뷰와 함께 merge 여/부를 결정하게됩니다.

## 📪 연락처
FQS-sdk에 대한 질문이나 피드백이 있으시면 다음의 이메일로 연락해 주세요: kw4u1223@gmail.com

## 📝 라이센스
```
                                 Apache License
                           Version 2.0, January 2004
                        http://www.apache.org/licenses/

   TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

   1. Definitions.

      "License" shall mean the terms and conditions for use, reproduction,
      and distribution as defined by Sections 1 through 9 of this document.

      "Licensor" shall mean the copyright owner or entity authorized by
      the copyright owner that is granting the License.

      "Legal Entity" shall mean the union of the acting entity and all
      other entities that control, are controlled by, or are under common
      control with that entity. For the purposes of this definition,
      "control" means (i) the power, direct or indirect, to cause the
      direction or management of such entity, whether by contract or
      otherwise, or (ii) ownership of fifty percent (50%) or more of the
      outstanding shares, or (iii) beneficial ownership of such entity.

      "You" (or "Your") shall mean an individual or Legal Entity
      exercising permissions granted by this License.

      "Source" form shall mean the preferred form for making modifications,
      including but not limited to software source code, documentation
      source, and configuration files.

      "Object" form shall mean any form resulting from mechanical
      transformation or translation of a Source form, including but
      not limited to compiled object code, generated documentation,
      and conversions to other media types.

      "Work" shall mean the work of authorship, whether in Source or
      Object form, made available under the License, as indicated by a
      copyright notice that is included in or attached to the work
      (an example is provided in the Appendix below).

      "Derivative Works" shall mean any work, whether in Source or Object
      form, that is based on (or derived from) the Work and for which the
      editorial revisions, annotations, elaborations, or other modifications
      represent, as a whole, an original work of authorship. For the purposes
      of this License, Derivative Works shall not include works that remain
      separable from, or merely link (or bind by name) to the interfaces of,
      the Work and Derivative Works thereof.

      "Contribution" shall mean any work of authorship, including
      the original version of the Work and any modifications or additions
      to that Work or Derivative Works thereof, that is intentionally
      submitted to Licensor for inclusion in the Work by the copyright owner
      or by an individual or Legal Entity authorized to submit on behalf of
      the copyright owner. For the purposes of this definition, "submitted"
      means any form of electronic, verbal, or written communication sent
      to the Licensor or its representatives, including but not limited to
      communication on electronic mailing lists, source code control systems,
      and issue tracking systems that are managed by, or on behalf of, the
      Licensor for the purpose of discussing and improving the Work, but
      excluding communication that is conspicuously marked or otherwise
      designated in writing by the copyright owner as "Not a Contribution."

      "Contributor" shall mean Licensor and any individual or Legal Entity
      on behalf of whom a Contribution has been received by Licensor and
      subsequently incorporated within the Work.

   2. Grant of Copyright License. Subject to the terms and conditions of
      this License, each Contributor hereby grants to You a perpetual,
      worldwide, non-exclusive, no-charge, royalty-free, irrevocable
      copyright license to reproduce, prepare Derivative Works of,
      publicly display, publicly perform, sublicense, and distribute the
      Work and such Derivative Works in Source or Object form.

   3. Grant of Patent License. Subject to the terms and conditions of
      this License, each Contributor hereby grants to You a perpetual,
      worldwide, non-exclusive, no-charge, royalty-free, irrevocable
      (except as stated in this section) patent license to make, have made,
      use, offer to sell, sell, import, and otherwise transfer the Work,
      where such license applies only to those patent claims licensable
      by such Contributor that are necessarily infringed by their
      Contribution(s) alone or by combination of their Contribution(s)
      with the Work to which such Contribution(s) was submitted. If You
      institute patent litigation against any entity (including a
      cross-claim or counterclaim in a lawsuit) alleging that the Work
      or a Contribution incorporated within the Work constitutes direct
      or contributory patent infringement, then any patent licenses
      granted to You under this License for that Work shall terminate
      as of the date such litigation is filed.

   4. Redistribution. You may reproduce and distribute copies of the
      Work or Derivative Works thereof in any medium, with or without
      modifications, and in Source or Object form, provided that You
      meet the following conditions:

      (a) You must give any other recipients of the Work or
          Derivative Works a copy of this License; and

      (b) You must cause any modified files to carry prominent notices
          stating that You changed the files; and

      (c) You must retain, in the Source form of any Derivative Works
          that You distribute, all copyright, patent, trademark, and
          attribution notices from the Source form of the Work,
          excluding those notices that do not pertain to any part of
          the Derivative Works; and

      (d) If the Work includes a "NOTICE" text file as part of its
          distribution, then any Derivative Works that You distribute must
          include a readable copy of the attribution notices contained
          within such NOTICE file, excluding those notices that do not
          pertain to any part of the Derivative Works, in at least one
          of the following places: within a NOTICE text file distributed
          as part of the Derivative Works; within the Source form or
          documentation, if provided along with the Derivative Works; or,
          within a display generated by the Derivative Works, if and
          wherever such third-party notices normally appear. The contents
          of the NOTICE file are for informational purposes only and
          do not modify the License. You may add Your own attribution
          notices within Derivative Works that You distribute, alongside
          or as an addendum to the NOTICE text from the Work, provided
          that such additional attribution notices cannot be construed
          as modifying the License.

      You may add Your own copyright statement to Your modifications and
      may provide additional or different license terms and conditions
      for use, reproduction, or distribution of Your modifications, or
      for any such Derivative Works as a whole, provided Your use,
      reproduction, and distribution of the Work otherwise complies with
      the conditions stated in this License.

   5. Submission of Contributions. Unless You explicitly state otherwise,
      any Contribution intentionally submitted for inclusion in the Work
      by You to the Licensor shall be under the terms and conditions of
      this License, without any additional terms or conditions.
      Notwithstanding the above, nothing herein shall supersede or modify
      the terms of any separate license agreement you may have executed
      with Licensor regarding such Contributions.

   6. Trademarks. This License does not grant permission to use the trade
      names, trademarks, service marks, or product names of the Licensor,
      except as required for reasonable and customary use in describing the
      origin of the Work and reproducing the content of the NOTICE file.

   7. Disclaimer of Warranty. Unless required by applicable law or
      agreed to in writing, Licensor provides the Work (and each
      Contributor provides its Contributions) on an "AS IS" BASIS,
      WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
      implied, including, without limitation, any warranties or conditions
      of TITLE, NON-INFRINGEMENT, MERCHANTABILITY, or FITNESS FOR A
      PARTICULAR PURPOSE. You are solely responsible for determining the
      appropriateness of using or redistributing the Work and assume any
      risks associated with Your exercise of permissions under this License.

   8. Limitation of Liability. In no event and under no legal theory,
      whether in tort (including negligence), contract, or otherwise,
      unless required by applicable law (such as deliberate and grossly
      negligent acts) or agreed to in writing, shall any Contributor be
      liable to You for damages, including any direct, indirect, special,
      incidental, or consequential damages of any character arising as a
      result of this License or out of the use or inability to use the
      Work (including but not limited to damages for loss of goodwill,
      work stoppage, computer failure or malfunction, or any and all
      other commercial damages or losses), even if such Contributor
      has been advised of the possibility of such damages.

   9. Accepting Warranty or Additional Liability. While redistributing
      the Work or Derivative Works thereof, You may choose to offer,
      and charge a fee for, acceptance of support, warranty, indemnity,
      or other liability obligations and/or rights consistent with this
      License. However, in accepting such obligations, You may act only
      on Your own behalf and on Your sole responsibility, not on behalf
      of any other Contributor, and only if You agree to indemnify,
      defend, and hold each Contributor harmless for any liability
      incurred by, or claims asserted against, such Contributor by reason
      of your accepting any such warranty or additional liability.

   END OF TERMS AND CONDITIONS

   APPENDIX: How to apply the Apache License to your work.

      To apply the Apache License to your work, attach the following
      boilerplate notice, with the fields enclosed by brackets "[]"
      replaced with your own identifying information. (Don't include
      the brackets!)  The text should be enclosed in the appropriate
      comment syntax for the file format. We also recommend that a
      file or class name and description of purpose be included on the
      same "printed page" as the copyright notice for easier
      identification within third-party archives.

   Copyright [yyyy] [name of copyright owner]

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
```

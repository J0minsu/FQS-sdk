package com.f4.fqs.javaSdk.constants;

import java.time.Duration;

public interface FQSConstants {

  String SECRET_KEY = "X-Secret-Key";

  // 서버 주소를 따로 주지 않으면 쓰는 기본값이에요 (로컬 개발용).
  // 운영에서는 getInstance(serverUrl, ...) 나 시스템 프로퍼티 fqs.server-url, 환경변수 FQS_SERVER_URL 로 지정해요.
  String DEFAULT_SERVER_URL = "http://localhost:19091";
  String SERVER_URL_PROPERTY = "fqs.server-url";
  String SERVER_URL_ENV = "FQS_SERVER_URL";

  // 타임아웃 기본값. FQS 가 느려져도 고객 서비스의 스레드가 무한정 묶이지 않게 해요.
  Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(3);
  Duration DEFAULT_REQUEST_TIMEOUT = Duration.ofSeconds(5);

  // HEADER TYPE
  String CONTENT_TYPE = "Content-Type";
  String APPLICATION_JSON = "application/json";

  // ENDPOINT
  String QUEUE_MANAGE_ENDPOINT = "queue";
  String ENQUEUE_ENDPOINT = "/add";
  String DEQUEUE_ENDPOINT = "/consume";
  String RETRIEVE_QUEUE_ENDPOINT = "/ranks";

  // HTTP METHOD
  String POST = "POST";
  String GET = "GET";

  // PARAM
  String SIZE = "size";
  String IDENTIFIER = "identifier";

  // ERROR CODE
  String NOT_IN_QUEUE_ERROR = "QUEUE_001";
  String ALREADY_ADMITTED_ERROR = "QUEUE_003";

}

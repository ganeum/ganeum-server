# ganeum-server

가늠 앱(`ganeum-app`)이 부르는 서버예요. Spring Boot 4.2, Java 25를 써요.

설계 문서는 Notion [GANEUM](https://app.notion.com/p/3b62a759d91881989310c773566a1bbe)에 있고, 구현 순서는 [개발 마일스톤](https://app.notion.com/p/4282a759d91881968ce4c4e09eb3850b)을 따라요.

## 로컬에서 실행

```bash
./gradlew bootRun   # http://localhost:8080/actuator/health
./gradlew build     # 컴파일 + 테스트
```

## 패키지

`com.ganeum` 아래를 도메인별로 나눠요. 각 패키지가 맡는 일은 그 패키지의 `package-info.java`에 적어 뒀어요.

| 패키지 | 도메인 |
| --- | --- |
| `account` | 계정 |
| `catalog` | 카탈로그 |
| `search` | 검색 |
| `source` | 가격 원본과 기준가 계산 |
| `online` | 온라인 가격 |
| `pricecheck` | 판정 흐름 |
| `judgment` | 판정 규칙 |
| `records` | 내 기록 |
| `ganeumi` | 가느미 |

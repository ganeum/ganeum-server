# ganeum-server

가늠 앱(`ganeum-app`)이 부르는 서버예요. Spring Boot 4.1, Java 25, MySQL 8.4(운영은 OCI MySQL HeatWave)를 써요.

설계 문서는 Notion [GANEUM](https://app.notion.com/p/3b62a759d91881989310c773566a1bbe)에 있어요.

| 문서 | 내용 |
| --- | --- |
| [가늠 서버 API](https://app.notion.com/p/4222a759d91881a6adf2f8b013844722) | API 36개의 요청 · 응답 |
| [DB 테이블 설계](https://app.notion.com/p/4232a759d9188142bb51c5c8784854d2) | 테이블 31개, ERD용 SQL, 이 레포의 `V1__init.sql` |
| [판정 방식](https://app.notion.com/p/4222a759d9188163abf2f6277f889625) | 싸다 · 비싸다를 정하는 규칙 |

카탈로그 원본 데이터는 [ganeum-catalog](https://github.com/ganeum/ganeum-catalog)에 있어요.

## 로컬에서 실행

Docker가 켜져 있어야 해요. `bootRun`이 `compose.yaml`의 MySQL을 띄우고, Flyway가 `src/main/resources/db/migration`을 적용해요.

```bash
./gradlew bootRun     # http://localhost:8080/actuator/health
./gradlew build       # spotlessCheck + 테스트 (Testcontainers MySQL)
./gradlew spotlessApply
```

## DB 규칙

자세한 규칙은 Notion「DB 테이블 설계」의 공통 규칙을 따라요. 코드를 쓸 때 자주 걸리는 것만 적어요.

- 물리 외래키는 걸지 않아요. 관계는 Notion 문서와 ERD용 SQL에만 있어요. `SchemaTest`가 외래키가 생기면 실패해요.
- 상품 id는 카탈로그가 1,000,000 미만, 서버가 온라인에서 등록하는 상품은 1,000,000부터예요.
- 시각은 `DATETIME(3)` UTC로 저장하고, API가 `+09:00`으로 바꿔 보내요.
- 마이그레이션 파일은 `V{번호}__{설명}.sql`이에요. main에 들어간 파일은 고치지 않고 새 파일을 더해요.

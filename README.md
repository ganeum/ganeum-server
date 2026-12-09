# ganeum-server

가늠 앱(`ganeum-app`)이 부르는 서버예요. Spring Boot 4.2, Java 25를 써요.

설계 문서는 Notion [GANEUM](https://app.notion.com/p/3b62a759d91881989310c773566a1bbe)에 있고, 구현 순서는 [개발 마일스톤](https://app.notion.com/p/4282a759d91881968ce4c4e09eb3850b)을 따라요.

## 로컬에서 실행

Docker가 켜져 있어야 해요. `bootRun`이 `compose.yaml`의 MySQL 8.4를 띄우고 접속 정보도 거기서 읽어요. 테스트는 Testcontainers로 MySQL을 따로 띄워요.

```bash
./gradlew bootRun   # http://localhost:8080/actuator/health
./gradlew build     # 컴파일 + 테스트
```

로컬 DB에 직접 접속하려면 `127.0.0.1:13306`, DB·사용자·비밀번호는 `compose.yaml`에 있어요.

### 카탈로그 넣기

카탈로그(카테고리·품목·상품·별칭·원천 코드)의 원본은 서버 DB예요. DB를 새로 만들었을 때 한 번만, [ganeum-catalog](https://github.com/ganeum/ganeum-catalog)의 `scripts/export_sql.py`로 만든 SQL을 넣어요. 방법은 ganeum-catalog README의 「서버 DB에 카탈로그 넣기」에 있어요. 서버 코드에는 이 일을 하는 코드를 두지 않아요.

## 테스트

- 서버 전체를 띄우는 테스트는 `IntegrationTestSupport`를 상속해요. `mockMvc`도 여기서 받아 써요. 모든 통합 테스트가 같은 설정을 쓰면 스프링 컨텍스트가 캐시되어 MySQL 컨테이너가 한 번만 떠요. 테스트 클래스에 `@MockitoBean`처럼 설정을 바꾸는 것을 더하면 컨텍스트와 컨테이너가 하나 더 생겨서 느려져요.
- 컨트롤러 하나만 볼 때는 `@WebMvcTest`를 써요. DB를 띄우지 않아서 빨라요.
- **테스트 사이 데이터 정리:** 테스트마다 시작 전에 모든 테이블을 비워요(`flyway_schema_history` 제외). `IntegrationTestSupport`의 `@BeforeEach`가 해요.
  - `@Transactional` 롤백은 쓰지 않아요. 테스트가 트랜잭션 안에서 돌면 실제 요청에서는 나는 `LazyInitializationException`(`open-in-view: false`)이나 커밋 시점의 제약 위반을 테스트가 놓쳐요.
- 실제 DB와 같은 MySQL 8.4로 테스트해요. H2는 MySQL과 SQL 문법·타입·제약이 달라서, H2에서 통과해도 MySQL에서 실패할 수 있어요.

## 인증

- 요청은 `Authorization: Bearer <토큰>` 헤더로 보내요. 비회원 토큰(`gst_…`)은 `POST /api/v1/auth/guest`로 받아요.
- `/api/v1/auth/**`와 `/actuator/health`만 토큰 없이 부를 수 있어요. 나머지는 토큰이 없거나 틀리거나 만료되면 401 `ERR_UNAUTHENTICATED`예요.
- 회원 전용 API(`/api/v1/users/**` 등)에 비회원 토큰을 보내면 403 `ERR_FORBIDDEN`이에요. 회원 전용 API를 만들면 `SecurityConfig`의 회원 전용 목록에 더해요.
- 컨트롤러는 `@AuthenticationPrincipal LoginAccount account`로 지금 요청한 계정(id, GUEST·MEMBER)을 받아요.
- 401·403은 Spring Security 필터에서 나서 `@RestControllerAdvice`가 바로 잡지 못해요. 그래서 `SecurityErrorHandler`가 예외를 MVC 예외 처리기(`HandlerExceptionResolver`)로 넘기고, `GlobalExceptionHandler`가 다른 오류와 같은 ProblemDetail로 응답해요.

## 패키지

`com.ganeum` 바로 아래 패키지 하나가 Spring Modulith 모듈 하나예요. 각 모듈이 맡는 일은 그 패키지의 `package-info.java`에 적어 뒀어요.

| 모듈 | 도메인 | 안에 둔 하위 패키지 |
| --- | --- | --- |
| `account` | 계정 | |
| `catalog` | 카탈로그 | `search`(글자 조각 검색) |
| `source` | 가격 원본과 기준가 계산 | `online`(온라인 가격 배치) |
| `pricecheck` | 판정 | `judgment`(판정 규칙) |
| `records` | 내 기록 | |
| `ganeumi` | 가느미 | |
| `global` | 공유: 응답 감싸기, 오류 응답, JSON 시각 형식 | 모두 공개(OPEN) |

### 모듈 사이 규칙 (`ModularityTest`, Spring Modulith)

- 다른 모듈에는 모듈 최상위 패키지에 둔 것만 공개돼요(예: `com.ganeum.account.AccountApi`). `entity` · `repository` · `service` · `controller` 같은 하위 패키지는 그 모듈 안에서만 써요.
- 모듈끼리 서로 참조하는 순환은 안 돼요.
- `global`은 OPEN 모듈이라 하위 패키지까지 모두 공개돼요.

### 모듈 안 규칙 (`ArchitectureTest`, ArchUnit)

모듈 안은 `controller` · `service` · `repository` · `entity` · `dto`로 나눠요.

- `global`은 도메인 모듈을 참조하지 않아요. Modulith는 상대 모듈이 공개한 것을 쓰는 참조는 막지 않아서 ArchUnit으로 따로 막아요.
- 참조는 controller → service → repository 한 방향이에요. 컨트롤러는 리포지토리와 엔티티를 직접 쓰지 않아요.
- `@RestController`는 `controller`, `@Service`는 `service`, 리포지토리 인터페이스는 `repository`, `@Entity`는 `entity` 패키지에 둬요.
- 쿼리 결과를 받는 프로젝션 record는 `repository/projection`에 둬요(예: `CategoryItemCount`). API 응답 DTO(`dto`)와 구분하려는 거예요.

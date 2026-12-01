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

## 테스트

- 서버 전체를 띄우는 테스트는 `IntegrationTestSupport`를 상속해요. `mockMvc`도 여기서 받아 써요. 모든 통합 테스트가 같은 설정을 쓰면 스프링 컨텍스트가 캐시되어 MySQL 컨테이너가 한 번만 떠요. 테스트 클래스에 `@MockitoBean`처럼 설정을 바꾸는 것을 더하면 컨텍스트와 컨테이너가 하나 더 생겨서 느려져요.
- 컨트롤러 하나만 볼 때는 `@WebMvcTest`를 써요. DB를 띄우지 않아서 빨라요.
- **테스트 사이 데이터 정리:** 테스트마다 시작 전에 모든 테이블을 비워요(`flyway_schema_history` 제외). 첫 테이블이 생기는 M1-1에서 `IntegrationTestSupport`의 `@BeforeEach`로 넣어요.
  - `@Transactional` 롤백은 쓰지 않아요. 테스트가 트랜잭션 안에서 돌면 실제 요청에서는 나는 `LazyInitializationException`(`open-in-view: false`)이나 커밋 시점의 제약 위반을 테스트가 놓쳐요.
- 실제 DB와 같은 MySQL 8.4로 테스트해요. H2는 MySQL과 SQL 문법·타입·제약이 달라서, H2에서 통과해도 MySQL에서 실패할 수 있어요.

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

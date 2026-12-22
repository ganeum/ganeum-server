# 개발 문서

서버 코드를 고칠 때 지키는 규칙과 그 이유예요. 프로젝트 소개와 실행 방법은 [README](../README.md)에 있어요.

설계 문서는 Obsidian 보관소의 `~/Desktop/Second Brain/가늠/` 폴더에 있고(첫 화면은 `GANEUM.md`), 구현 순서는 「개발 마일스톤」 노트를 따라요. Notion GANEUM은 옮기기 전 문서를 읽기 전용으로 남겨 둔 것이라 고치지 않아요.

## 로컬 DB

`bootRun`이 `compose.yaml`의 MySQL 8.4를 띄우고 접속 정보도 거기서 읽어요. 테스트는 Testcontainers로 MySQL을 따로 띄워요. 로컬 DB에 직접 접속하려면 `127.0.0.1:13306`을 쓰고, DB 이름과 사용자, 비밀번호는 `compose.yaml`에서 확인해요.

## 카탈로그 넣기

카탈로그(카테고리, 품목, 상품, 별칭, 원천 코드)의 원본은 서버 DB예요. DB를 새로 만들었을 때 한 번만, [ganeum-catalog](https://github.com/ganeum/ganeum-catalog)(비공개)의 `scripts/export_sql.py`로 만든 SQL을 넣어요. 방법은 ganeum-catalog README의 「서버 DB에 카탈로그 넣기」에 있어요. 서버 코드에는 이 일을 하는 코드를 두지 않아요.

## 테스트

- 서버 전체를 띄우는 테스트는 `IntegrationTestSupport`를 상속해요. `mockMvc`와 `dslContext`도 여기서 받아 써요. 모든 통합 테스트가 같은 설정을 쓰면 스프링 컨텍스트가 캐시되어 MySQL 컨테이너가 한 번만 떠요. 테스트 클래스에 `@MockitoBean`처럼 설정을 바꾸는 것을 더하면 컨텍스트와 컨테이너가 하나 더 생겨서 느려져요.
- 컨트롤러 하나만 볼 때는 `@WebMvcTest`를 써요. DB를 띄우지 않아서 빨라요.
- 입력만으로 결과가 정해지는 코드(cursor, 검색어 정리, 검색 인덱스, 앞으로의 label 만들기와 판정 계산)는 스프링 없이 객체를 직접 만들어 단위 테스트해요. 제약, 쿼리, 트랜잭션처럼 DB가 보장하는 것은 통합 테스트로 봐요.
- **테스트 이름:** 메서드 이름은 영어로 짓고, 무엇을 확인하는지 `@DisplayName`에 한국어로 적어요.
- **요청 JSON:** 역슬래시로 따옴표를 이스케이프하지 않고 텍스트 블록(`"""`)으로 써요. 여러 테스트가 쓰는 요청은 `BookmarkApiTestSupport`처럼 이름 붙은 메서드나 상수로 만들어요.
- **테스트 데이터:** 문자열 SQL을 쓰지 않아요. 엔티티가 없는 테이블(카탈로그 등)은 jOOQ(`dslContext.insertInto(ITEM, …)`)로, 엔티티가 있으면 JPA 리포지토리로 넣어요. 칼럼 이름이나 타입이 틀리면 컴파일에서 잡혀요.
- **테스트 사이 데이터 정리:** 테스트마다 시작 전에 jOOQ 생성 코드에 있는 모든 테이블을 비워요(`flyway_schema_history`는 생성 코드에 없어요). `IntegrationTestSupport`의 `@BeforeEach`가 해요.
  - `@Transactional` 롤백은 쓰지 않아요. 테스트가 트랜잭션 안에서 돌면 실제 요청에서는 나는 `LazyInitializationException`(`open-in-view: false`)이나 커밋 시점의 제약 위반을 테스트가 놓쳐요.
- 실제 DB와 같은 MySQL 8.4로 테스트해요. H2는 MySQL과 SQL 문법, 타입, 제약이 달라서, H2에서 통과해도 MySQL에서 실패할 수 있어요.

## DB 접근

스키마는 Flyway(`src/main/resources/db/migration`)가 관리해요. 읽기와 쓰기는 도구를 나눠요(12-09 결정).

| 하는 일 | 도구 | 둘 곳 |
| --- | --- | --- |
| API 응답용 조회(목록, 상세, 집계, 검색) | jOOQ | `repository/query/XxxQueryRepository`, 응답 DTO로 바로 받아요 |
| 엔티티를 읽어 고치고 저장하기, 그 전의 `findById` 같은 단순 조회 | JPA | `repository/command/XxxRepository`(Spring Data) |

- **jOOQ 코드 생성:** `./gradlew build`가 `generateJooqClasses`를 먼저 돌려요. MySQL 8.4 컨테이너에 Flyway 마이그레이션을 적용하고, 그 스키마로 `build/generated-jooq`의 `com.ganeum.global.jooq`(테이블과 칼럼 클래스)를 만들어요. 마이그레이션 파일이 바뀌지 않으면 다시 만들지 않아요. Docker가 필요해요.
- **같은 트랜잭션:** jOOQ와 JPA는 같은 커넥션과 트랜잭션을 써요. 다만 JPA가 아직 DB에 보내지 않은 변경(저장 지연)은 jOOQ에 보이지 않아요. 같은 트랜잭션에서 JPA로 바꾼 뒤 jOOQ로 읽어야 하면 먼저 `entityManager.flush()`를 불러요(`JpaJooqTransactionTest`).

## 카탈로그 검색

- 품목, 별칭, 상품명을 Lucene 인덱스로 서버 메모리에 둬요. 검색과 인덱스 교체는 `catalog/service/CatalogSearchService`, Lucene 인덱스 한 벌과 검색 로직은 `catalog/search/SearchIndexSnapshot`이에요. 원본은 DB예요.
- 서버가 뜰 때 만들고, 1분마다 최신 카탈로그 버전(`catalog_version`)이 바뀌었는지 보고 다시 만들어요. 서버가 여러 대여도 각자 DB에서 만들어서 1분 안에 같아져요.
- 이름에서 공백과 기호를 뺀 뒤 두 글자 조각과 한 글자 조각으로 나눠 찾고(BM25), 이름이나 별칭이 검색어와 똑같으면 앞에 둬요. 결과 모양은 「일반 검색(CAT-03)」 문서의 items예요.
- **API:** `GET /api/v1/search`(CAT-03)가 `CatalogSearchService`를 불러요. 가느미의 `search_catalog` 도구도 같은 결과를 써요.
- **평가:** `CatalogSearchEvaluationTest`가 실제 카탈로그(`src/test/resources/catalog-8e47df3`)에서 평가 세트(`search/eval-set.tsv`)로 상위 20개 재현율과 1위 비율을 재요. 기준 아래로 내려가면 실패해요. 검색을 고치면 이 숫자부터 봐요.

## 인증

- 요청은 `Authorization: Bearer <토큰>` 헤더로 보내요. 비회원 토큰(`gst_…`)은 `POST /api/v1/auth/guest`로 받아요.
- `/api/v1/auth/**`와 `/actuator/health`만 토큰 없이 부를 수 있어요. 나머지는 토큰이 없거나 틀리거나 만료되면 401 `ERR_UNAUTHENTICATED`예요.
- 회원 전용 API(`/api/v1/users/**` 등)에 비회원 토큰을 보내면 403 `ERR_FORBIDDEN`이에요. 회원 전용 API를 만들면 `SecurityConfig`의 회원 전용 목록에 더해요.
- 컨트롤러는 `@AuthenticationPrincipal LoginAccount account`로 지금 요청한 계정(id, GUEST 또는 MEMBER)을 받아요.
- 401과 403은 Spring Security 필터에서 나서 `@RestControllerAdvice`가 바로 잡지 못해요. 그래서 `SecurityErrorHandler`가 예외를 MVC 예외 처리기(`HandlerExceptionResolver`)로 넘기고, `GlobalExceptionHandler`가 다른 오류와 같은 ProblemDetail로 응답해요.

## 배포

- 인프라(ECS Fargate, RDS, 도메인)는 [ganeum-infra](https://github.com/ganeum/ganeum-infra)(비공개)의 Terraform으로 관리해요. 운영 환경은 그 README를 봐요.
- `main`에 머지되어 CI가 통과하면 `Deploy` 워크플로가 jar를 만들고, ARM64 이미지를 ECR에 올리고, ECS 서비스를 롤링으로 갱신해요. AWS 권한은 OIDC로 받아서 저장소에 접근 키를 두지 않아요. Actions 화면에서 손으로 실행할 수도 있어요.
- 운영 DB 접속 정보는 태스크 정의가 환경 변수(`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`)로 넣어요. 비밀번호는 Secrets Manager에 있어요. 그래서 `application.yml`에는 DB 설정을 두지 않아요.
- jOOQ 코드 생성에 Docker가 필요해서 jar는 이미지 밖에서 만들고, `Dockerfile`은 그 jar를 복사만 해요.

## 패키지

`com.ganeum` 바로 아래 패키지 하나가 Spring Modulith 모듈 하나예요. 각 모듈이 맡는 일은 그 패키지의 `package-info.java`에 적어 뒀어요.

| 모듈 | 도메인 | 안에 둔 하위 패키지 |
| --- | --- | --- |
| `account` | 계정 | |
| `catalog` | 카탈로그 | `search`(글자 조각 검색) |
| `source` | 가격 원본과 기준가 계산 | `online`(온라인 가격 배치) |
| `pricecheck` | 판정 | `judgment`(판정 규칙) |
| `bookmark` | 북마크 | |
| `ganeumi` | 가느미 | |
| `global` | 공유: 응답 감싸기, 오류 응답, JSON 시각 형식, 페이지 cursor, jOOQ 생성 코드 | 모두 공개(OPEN) |

### 모듈 사이 규칙 (`ModularityTest`, Spring Modulith)

- 다른 모듈에는 모듈 최상위 패키지에 둔 것만 공개돼요(예: `com.ganeum.account.AccountApi`). `entity`, `repository`, `service`, `controller` 같은 하위 패키지는 그 모듈 안에서만 써요.
- 모듈끼리 서로 참조하는 순환은 안 돼요.
- `global`은 OPEN 모듈이라 하위 패키지까지 모두 공개돼요.

### 모듈 안 규칙 (`ArchitectureTest`, ArchUnit)

모듈 안은 `controller`, `service`, `repository`, `entity`, `dto`로 나눠요.

- `global`은 도메인 모듈을 참조하지 않아요. Modulith는 상대 모듈이 공개한 것을 쓰는 참조는 막지 않아서 ArchUnit으로 따로 막아요.
- 참조는 controller → service → repository 한 방향이에요. 컨트롤러는 리포지토리와 엔티티를 직접 쓰지 않아요.
- `@RestController`는 `controller`, `@Service`는 `service`, `@Entity`는 `entity` 패키지에 둬요.
- JPA 리포지토리 인터페이스는 `repository/command`에 두고, `DSLContext`(jOOQ)는 `repository/query`의 클래스만 써요.

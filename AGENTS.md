# AGENTS.md

## 설계 문서

API 명세, 테이블 설계, 제품 규칙은 Obsidian 보관소의 `~/Desktop/Second Brain/가늠/`에 있다(첫 화면은 `GANEUM.md`). 구현 순서는 「개발 마일스톤」 노트를 따른다. 아래 규칙의 이유와 검색, 배포 설명은 「서버 연결과 데이터 저장」 노트에 있다. Notion GANEUM은 옮기기 전 문서라 고치지 않는다.

## 주석

기본은 주석을 달지 않는다. 지우면 다음 사람이 코드를 잘못 고칠 만한 이유가 있을 때만 단다. 그 내용이 README나 명세에 있으면 달지 않는다.

쓸 때는 꼭 필요한 이유 하나만 짧은 한 문장으로 적는다. 무엇을 막으려는 것인지, 무엇과 같아야 하는지면 충분하다. 동작 원리, 고르지 않은 방법, 자세한 배경은 PR 본문에 적는다.

남기는 것:
- 코드만으로는 안 보이는 제약 (예: 쿼리 칼럼 별칭이 record 필드 이름과 같아야 함)
- 일부러 다르게 한 이유 (예: 빈 catch, 자동 번호를 쓰지 않는 id)
- 숫자 상수의 근거 (예: limit 최대 300)

쓰지 않는 것:
- 코드를 말로 다시 옮긴 설명 (메서드 이름, 쿼리, 테스트 이름으로 이미 보이는 것)
- API 명세에 있는 내용 (응답 필드 뜻, null 의미, 오류 코드)
- 어긋나면 저장할 때나 테스트에서 바로 드러나는 것 (예: enum 이름이 DB CHECK와 같아야 함)
- 작업 이력 (카드 번호, "M2-4에서 바꿈", 이전 구현)
- 뻔한 DTO, enum, getter의 Javadoc, 구분선, TODO
- 단, 테스트의 `// given`, `// when`, `// then`은 예외로 항상 단다. 규칙은 「테스트」에 있다.
- 나열에 가운데점(·)을 쓰지 않는다. 쉼표나 "와/과"로 쓴다. 주석뿐 아니라 README와 템플릿 같은 문서도 같다.

## 코드 스타일

- 삼항 연산자(`a ? b : c`)를 쓰지 않는다. `if`와 이른 `return`으로 나눈다.
- 이름은 무엇을 담는지 드러나게 짓는다. `row`, `rows`, `page`, `body`, `json`, `ex`, `e`, `gen`처럼 모양이나 줄임말만 있는 이름 대신 `fetchedItems`, `pageItems`, `responseBody`, `cursorJson`, `exception`처럼 쓴다. `id`처럼 뜻이 분명한 짧은 이름은 괜찮다. 상수는 값의 종류까지 적는다(`MEMBER_ONLY`가 아니라 `MEMBER_ONLY_ENDPOINT`).
- 외부 제공자나 출처가 여럿이면 인터페이스 하나와 제공자마다 구현 하나로 나눈다(예: `SocialClient`와 `KakaoClient`, `GoogleClient`, `AppleClient`). 서비스에 제공자별 분기를 두지 않는다.

## 패키지와 모듈

- `com.ganeum` 바로 아래 패키지 하나가 Spring Modulith 모듈 하나다. 맡는 일은 그 패키지의 `package-info.java`에 적는다.
- 모듈 안은 `controller`, `service`, `repository`, `entity`, `dto`로 나누고, 참조는 controller → service → repository 한 방향으로만 한다. 컨트롤러는 엔티티를 쓰지 않는다.
- 다른 모듈에 공개할 것만 모듈 최상위 패키지에 둔다. 모듈끼리 순환 참조하지 않는다. `global`은 모두 공개되고, 도메인 모듈을 참조하지 않는다.
- 참조와 위치 규칙은 `ModularityTest`와 `ArchitectureTest`가 검사한다.

## 설정

- 어디서나 같은 값은 `application.yml`, 운영 값은 `application-prod.yml`, 로컬 값은 `application-local.yml`에 둔다. 운영 프로파일은 `Dockerfile`이 켠다.
- 비밀 값은 저장소에 적지 않는다. `application-prod.yml`은 환경 변수로 받고, `application-local.yml`은 커밋하지 않는다. 새 비밀 값을 더하면 `application-local.yml.example`에도 예시 값을 적는다.

## DB 접근

- 스키마는 Flyway(`src/main/resources/db/migration`)로만 바꾼다. 이미 적용된 파일은 주석도 고치지 않는다(체크섬이 달라진다).
- API 응답용 조회(목록, 상세, 집계, 검색)는 jOOQ로 `repository/query/XxxQueryRepository`에 쓰고 DTO로 바로 받는다.
- 엔티티를 읽어 고치고 저장하는 일과 그 전의 `findById` 같은 단순 조회는 JPA로 `repository/command/XxxRepository`에 쓴다.
- 수집한 가격처럼 한 번에 수천 행을 넣는 일은 jOOQ로 `repository/bulk/XxxBulkRepository`에 쓴다. JPA는 한 행씩 넣어서 느리다.
- 같은 트랜잭션에서 JPA로 바꾼 것을 jOOQ로 읽기 전에 `entityManager.flush()`를 부른다.
- jOOQ 클래스(`com.ganeum.global.jooq`)는 빌드할 때 마이그레이션으로 만들어진다. 직접 고치지 않는다. Docker가 필요하다.

## 인증

- 컨트롤러는 요청한 계정을 `@AuthenticationPrincipal LoginAccount account`로 받는다.
- 토큰 없이 부를 수 있는 것은 `/api/v1/auth/**`(로그아웃 제외)와 `/actuator/health`뿐이다. 회원 전용 API를 만들면 `SecurityConfig`의 회원 전용 목록에 더한다.
- 가격 확인은 비회원도 하고, 저장은 회원만 한다. 북마크, 판정 이력, 구매 기록 API는 회원 전용이다.
- 관리자 API는 `/api/v1/admin/**`에 만든다. 관리자는 `ganeum.admin.account-ids`에 회원 번호로 정한다.

## 테스트

- 제약, 쿼리, 트랜잭션처럼 DB가 보장하는 것은 `IntegrationTestSupport`를 상속한 통합 테스트로 본다. H2를 쓰지 않는다.
- 입력만으로 결과가 정해지는 코드는 스프링 없이 단위 테스트한다. 컨트롤러 하나만 볼 때는 `@WebMvcTest`를 쓴다.
- 통합 테스트에 `@MockitoBean`처럼 스프링 설정을 바꾸는 것을 더하지 않는다. MySQL 컨테이너가 하나 더 뜬다.
- 통합 테스트에 `@Transactional`을 붙이지 않는다. 테이블은 `IntegrationTestSupport`가 테스트마다 비운다.
- 테스트 데이터는 문자열 SQL로 넣지 않는다. 엔티티가 있으면 JPA 리포지토리로, 없으면 jOOQ로 넣는다.
- 메서드 이름은 영어로 짓고, 확인하는 내용을 `@DisplayName`에 한국어로 적는다.
- 테스트 메서드는 `// given`, `// when`, `// then` 주석으로 나눈다. given에는 준비, when에는 확인하려는 동작, then에는 결과 확인을 둔다. API 테스트는 when에서 `ResultActions`를 변수에 담고 then에서 `andExpect`로 확인한다.
  - 준비할 것이 없으면 given을 뺀다.
  - 예외가 나는지 확인할 때처럼 실행과 확인을 나눌 수 없으면 `// when, then`으로 묶는다.
  - 앞 단계의 결과를 이어서 쓰면(다음 페이지 읽기, 같은 요청 다시 보내기) 단계마다 when과 then을 되풀이하고 `// when: 받은 cursor로 다음 페이지를 읽는다`처럼 무엇을 하는 단계인지 적는다.
- 요청 JSON은 텍스트 블록(`"""`)으로 쓴다. 여러 테스트가 쓰는 요청은 `BookmarkApiTestSupport`처럼 이름 붙은 메서드나 상수로 만든다. 요청 DTO로 만들지 않는다(필드 이름이 바뀐 것을 놓친다).
- 검색을 고치면 `CatalogSearchEvaluationTest`가 출력하는 재현율과 1위 비율을 고치기 전과 비교한다.

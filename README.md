# 가늠 서버

[![CI](https://github.com/ganeum/ganeum-server/actions/workflows/ci.yml/badge.svg)](https://github.com/ganeum/ganeum-server/actions/workflows/ci.yml)

장을 볼 때 「지금 이 가격에 사도 괜찮을까?」를 알려 주는 앱, **가늠**의 백엔드 서버입니다.

## 가늠이란

가늠은 매장에서 본 가격을 시세와 비교해 싼지, 보통인지, 비싼지 알려 주고, 어떤 자료를 근거로 판단했는지 함께 보여 주는 모바일 앱입니다. 비교에는 한국소비자원의 참가격, 농산물유통정보(KAMIS) 같은 공공 가격 데이터를 씁니다.

이 저장소는 앱이 사용하는 API와 데이터를 맡습니다. 지금은 가격 판단에 필요한 카탈로그와 계정, 북마크까지 만들었고, 가격 수집과 판정은 개발할 예정입니다.

## 주요 기능

### 지금 제공하는 기능

- **비회원 인증:** 가입하지 않아도 토큰을 받아 앱을 쓸 수 있습니다.
- **카탈로그 조회:** 물건을 카테고리 > 품목 > 상품으로 나누고(예: 가공식품 > 라면 > 신라면 5개입), 카테고리와 품목 목록을 제공합니다.
- **카탈로그 검색:** 품목, 별칭, 상품명을 글자 조각으로 찾습니다. 외부 검색 서버 없이 Lucene 인덱스를 서버 메모리에 둡니다.
- **북마크:** 자주 찾는 품목과 상품을 저장하고 조회하고 삭제합니다. 다른 계정의 북마크는 볼 수도 지울 수도 없습니다.

### 개발할 기능

- 카카오, Google, Apple 회원 로그인
- 공공 가격 데이터 수집과 기준가 계산
- 입력한 가격의 판정과 근거 제공
- 구매 기록과 아낀 금액 집계
- 대화로 가격을 물어보는 도우미 「가느미」

진행 상황은 [마일스톤](https://github.com/ganeum/ganeum-server/milestones)에서 볼 수 있습니다.

## 기술 스택

| 구분 | 기술 |
| --- | --- |
| 언어와 프레임워크 | Java 25, Spring Boot 4.2, Spring Security, Spring Modulith |
| 데이터베이스 | MySQL 8.4, Flyway |
| 데이터 접근 | Spring Data JPA(저장과 수정), jOOQ(조회) |
| 검색 | Apache Lucene |
| 테스트 | JUnit, Testcontainers, ArchUnit |
| 배포 | Docker, GitHub Actions, AWS ECS Fargate, Amazon RDS |

## 아키텍처

```mermaid
flowchart LR
    App["가늠 앱"] -->|HTTPS| ALB

    subgraph AWS
        ALB["로드 밸런서"] --> Server
        subgraph Server["가늠 서버 (ECS Fargate)"]
            API["API"] --> Search["Lucene 검색 인덱스"]
        end
        Server --> DB[("MySQL (RDS)")]
    end

    GitHub["GitHub Actions"] -->|main 머지 시 배포| Server
```

카탈로그의 원본은 MySQL입니다. 서버는 시작할 때 카탈로그를 읽어 검색 인덱스를 만들고, 1분마다 카탈로그가 바뀌었는지 확인해 다시 만듭니다.

### 모듈

서버 하나를 도메인별 모듈로 나눈 모듈러 모놀리스입니다. 모듈 사이의 참조 규칙은 테스트로 검사합니다.

| 모듈 | 맡는 일 | 상태 |
| --- | --- | --- |
| `account` | 계정, 토큰, 인증 | 비회원까지 구현 |
| `catalog` | 카테고리, 품목, 상품, 검색 | 구현 |
| `bookmark` | 품목 북마크와 상품 북마크 | 구현 |
| `source` | 가격 원본 수집과 기준가 계산 | 예정 |
| `pricecheck` | 가격 판정 | 예정 |
| `ganeumi` | 가느미 대화 | 예정 |
| `global` | 응답과 오류 형식, 페이지 cursor 같은 공통 코드 | 구현 |

## 시작하기

### 필요한 것

- JDK 25
- Docker: 로컬 MySQL, jOOQ 코드 생성, 통합 테스트에 씁니다.

### 실행

```bash
git clone https://github.com/ganeum/ganeum-server.git
cd ganeum-server
./gradlew bootRun
```

`compose.yaml`의 MySQL이 함께 실행되고 테이블도 자동으로 만들어집니다. <http://localhost:8080/actuator/health>에서 `UP`이 보이면 준비가 끝난 것입니다. 로컬 DB는 `127.0.0.1:13306`으로 접속하고, 계정은 `compose.yaml`에 있습니다.

### API 호출해 보기

비회원 토큰을 받아서 요청의 `Authorization` 헤더에 넣습니다. 아래 예시는 `jq`를 사용합니다.

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/guest \
  -H "Content-Type: application/json" \
  -d "{\"deviceId\": \"$(uuidgen)\"}" | jq -r .data.guestToken)

curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/bookmarks/items
```

카탈로그 데이터는 비공개 저장소에서 관리합니다. 데이터를 넣기 전에도 서버는 실행되지만, 카테고리와 품목 목록은 503을 응답하고 검색 결과는 비어 있습니다.

### 테스트

```bash
./gradlew build
```

## API

| 메서드 | 경로 | 설명 |
| --- | --- | --- |
| POST | `/api/v1/auth/guest` | 비회원 토큰 발급 |
| GET | `/api/v1/categories` | 카테고리 목록 |
| GET | `/api/v1/items` | 품목 목록 |
| GET | `/api/v1/search` | 품목과 상품 검색 |
| GET, POST | `/api/v1/bookmarks/items` | 품목 북마크 목록, 추가 |
| DELETE | `/api/v1/bookmarks/items/{id}` | 품목 북마크 삭제 |
| GET, POST | `/api/v1/bookmarks/products` | 상품 북마크 목록, 추가 |
| DELETE | `/api/v1/bookmarks/products/{id}` | 상품 북마크 삭제 |

비회원 토큰 발급을 빼고 모두 토큰이 필요합니다. 성공 응답은 `{ "success": true, "data": ... }` 형식이고, 삭제는 본문 없이 204를 응답합니다.

## 문서

- [AGENTS.md](AGENTS.md): 코드를 쓸 때 지키는 규칙(모듈, DB 접근, 인증, 테스트, 주석)

앱(`ganeum-app`), 카탈로그(`ganeum-catalog`), 인프라(`ganeum-infra`) 저장소는 비공개입니다.

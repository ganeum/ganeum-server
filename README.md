# 가늠 서버

[![CI](https://github.com/ganeum/ganeum-server/actions/workflows/ci.yml/badge.svg)](https://github.com/ganeum/ganeum-server/actions/workflows/ci.yml)

장을 볼 때 「지금 이 가격에 사도 괜찮을까?」를 알려 주는 앱, **가늠**의 백엔드 서버입니다.

## 가늠이란

매장에서는 눈앞의 가격이 평소 시세보다 싼지 비싼지 바로 알기 어렵습니다. 가늠은 사용자가 본 가격을 공공 가격 데이터와 비교해 싼지, 보통인지, 비싼지 알려 주고, 어떤 자료를 근거로 판단했는지 함께 보여 주는 모바일 앱입니다.

이 저장소는 앱이 사용하는 API와 카탈로그 검색, 가격 수집과 기준가 계산, 가격 판정, 대화 도우미 「가느미」를 맡습니다.

## 주요 기능

- **가격 판정:** 입력한 가격을 단위가격으로 바꿔 기준가와 비교합니다. 기준가의 ±5% 안이면 보통으로 판정합니다. 매장 가격과 온라인 가격은 합치지 않고 따로 판정합니다. 비싸다고 판정하면 쿠팡 파트너스 상품 링크를 함께 보여 줍니다.
- **근거 표시:** 판정마다 출처, 조사일, 표본 수를 함께 보여 줍니다. 비교할 매장 가격이 없으면 사용자 구매 기록으로 판정하고, 기록도 부족하면 같은 품목의 가격 범위를 참고로 보여 줍니다.
- **가느미:** 「우유 900ml 2,980원이면 괜찮아?」처럼 말로 물어보면 상품을 찾아 판정합니다. 음성과 가격표 사진으로도 물어볼 수 있습니다. 이때 앱이 기기에서 글자로 바꿔 보내므로 서버는 사진이나 음성을 받지 않습니다. 상품이나 가격이 모호하면 필요한 것만 되묻습니다.
- **카탈로그와 검색:** 물건을 카테고리 > 품목 > 상품으로 나누고(예: 가공식품 > 라면 > 신라면 5개입), 품목, 별칭, 상품명으로 찾습니다.
- **시세와 추이:** 품목과 상품의 기준가, 가격 추이 그래프, 많이 찾는 품목의 시세 순위를 제공합니다.
- **내 기록:** 가입하면 자주 찾는 품목과 상품을 북마크하고, 산 물건을 기록해 이번 달에 아낀 금액을 확인합니다.
- **로그인:** 가격은 가입하지 않아도 확인할 수 있고, 북마크와 구매 기록처럼 저장하는 기능은 회원만 씁니다. 카카오, Google, Apple로 로그인합니다.

## 기술적으로 신경 쓴 점

- **판정은 LLM이 아니라 서버 코드가 합니다.** 가느미에서 LLM은 사용자의 말을 보고 도구를 고르고, 검색 결과가 맞지 않으면 검색어를 고쳐 다시 찾습니다. 가격 계산과 판정은 서버가 정해진 규칙으로 처리합니다. LLM 호출이 실패하거나 15초를 넘으면 규칙만으로 답합니다.
- **가격 원본을 고치지 않습니다.** 데이터를 원본, 연결, 계산값의 세 층으로 나눴습니다. 품목 분류를 바꾸면 연결만 고치고, 과거 기준가는 원본에서 다시 계산합니다.
- **검색 서버를 따로 두지 않습니다.** Lucene 인덱스를 서버 메모리에 두고, 1분마다 카탈로그 버전을 확인해 바뀌었을 때만 다시 만듭니다.
- **유출된 토큰을 찾아냅니다.** refresh 토큰은 쓸 때마다 새로 바꿉니다. 이미 쓴 토큰이 다시 들어오면 유출로 보고, 같은 로그인에서 나온 refresh 토큰을 모두 폐기합니다.
- **설계 규칙을 테스트로 지킵니다.** Spring Modulith와 ArchUnit으로 모듈 사이의 참조와 계층 방향을 검사합니다. 통합 테스트는 Testcontainers로 운영과 같은 MySQL 8.4에서 실행합니다.

## 기술 스택

| 구분 | 기술 |
| --- | --- |
| 언어와 프레임워크 | Java 25, Spring Boot 4.2, Spring Security, Spring Modulith |
| 데이터베이스 | MySQL 8.4, Flyway |
| 데이터 접근 | Spring Data JPA(저장과 수정), jOOQ(조회와 대량 적재) |
| 검색 | Apache Lucene |
| LLM 연동 | Spring AI |
| 테스트 | JUnit, Testcontainers, ArchUnit |
| 인프라 | AWS(ECS Fargate, RDS, ALB, Route 53), Docker, Terraform |
| CI/CD | GitHub Actions |
| 모니터링 | Prometheus, Grafana, CloudWatch Logs |

## 아키텍처

![가늠 서버 아키텍처](.github/images/architecture.png)

- **요청:** 앱의 HTTPS 요청은 로드 밸런서를 거쳐 프라이빗 서브넷의 서버로 들어옵니다. 서버와 DB는 인터넷에서 바로 접속할 수 없습니다.
- **외부 호출:** 가격 수집, 소셜 로그인 확인, LLM과 쿠팡 파트너스 호출은 NAT 인스턴스를 거쳐 나갑니다. 비용을 줄이려고 NAT 게이트웨이 대신 작은 EC2 인스턴스를 씁니다.
- **배포:** `main`에 머지한 코드가 CI를 통과하면 GitHub Actions가 이미지를 ECR에 올리고 ECS 서비스를 갱신합니다.
- **모니터링:** Prometheus가 서버에서 응답 시간과 DB 커넥션 사용량 같은 지표를 가져오고, Grafana가 그래프로 보여 주며 이상이 있으면 알립니다. 서버나 NAT 인스턴스가 멈춰도 알림을 보낼 수 있도록 퍼블릭 서브넷의 별도 EC2 인스턴스에 두고, 외부에서 들어오는 포트는 열지 않습니다.

### 모듈

서버 하나를 도메인별 모듈로 나눈 모듈러 모놀리스입니다.

| 모듈 | 맡는 일 |
| --- | --- |
| `account` | 회원과 비회원, 소셜 로그인, 토큰, 비교 기본값 |
| `catalog` | 카테고리, 품목, 상품, 별칭, 검색 |
| `source` | 가격 원본 수집, 기준가와 추이 계산 |
| `pricecheck` | 가격 판정, 되묻기, 판정 이력 |
| `ganeumi` | 가느미 대화, LLM 도구 호출 |
| `bookmark` | 품목 북마크와 상품 북마크 |
| `purchase` | 구매 기록과 아낀 금액 |
| `global` | 응답과 오류 형식, 페이지 커서 같은 공통 코드 |

## 데이터 출처

| 출처 | 쓰는 곳 | 갱신 |
| --- | --- | --- |
| 한국소비자원 참가격 | 가공식품과 생활용품의 매장 가격 | 2~6주마다 |
| 한국농수산식품유통공사 KAMIS | 농축수산물의 매장 가격과 추이 | 평일마다 |
| 국가데이터처 온라인 수집 가격 | 온라인 가격 | 매일(약 11일 전 가격) |
| KOSIS 소비자물가지수 | 품목별 가격 추이 | 매달 |

## 시작하기

### 필요한 것

- JDK 25
- Docker: 로컬 MySQL, jOOQ 코드 생성, 통합 테스트에 씁니다.

### 실행

```bash
git clone https://github.com/ganeum/ganeum-server.git
cd ganeum-server
cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun
```

로컬에서는 `local` 프로파일로 실행합니다. 로컬에서 쓰는 비밀 값은 `application-local.yml`에 적고, 이 파일은 커밋되지 않습니다.

`compose.yaml`의 MySQL이 함께 실행되고 테이블도 자동으로 만들어집니다. <http://localhost:8080/actuator/health>에서 `UP`이 보이면 준비가 끝난 것입니다. 로컬 DB는 `127.0.0.1:13306`으로 접속하고, 계정은 `compose.yaml`에 있습니다.

### API 호출해 보기

비회원 토큰을 받아서 요청의 `Authorization` 헤더에 넣습니다. 아래 예시는 `jq`를 사용합니다.

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/guest \
  -H "Content-Type: application/json" \
  -d "{\"deviceId\": \"$(uuidgen)\"}" | jq -r .data.guestToken)

curl -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/v1/search?q=ramen"
```

이 저장소에는 카탈로그 데이터가 없습니다. 데이터를 넣기 전에도 서버는 실행되지만, 카테고리와 품목 목록은 503으로 응답하고 검색 결과는 비어 있습니다.

### 가격 수집

운영에서는 새벽 4시부터 7시까지 출처마다 정해진 시각에 받습니다. 로컬에서는 외부 API를 부르지 않습니다. 직접 받아 보려면 `application-local.yml`에 API 키를 적고 `ganeum.collection.enabled`를 `true`로 바꿉니다. 온라인 가격의 원본 파일은 운영에서는 S3에, 로컬에서는 임시 폴더의 `ganeum-raw`에 보관합니다.

### 참가격 과거 CSV 넣기

[공공데이터포털의 참가격 CSV](https://www.data.go.kr/data/3043385/fileData.do)를 관리자 토큰으로 올리면 뒤에서 적재합니다. 응답의 `fetchId`로 수집 기록에서 결과를 확인합니다. 상품과 매장을 이름으로 찾으므로 참가격 상품과 매장 정보를 먼저 수집해 두어야 합니다.

```bash
curl -X POST "http://localhost:8080/api/v1/admin/chamgagyeok-csv?fileName=20261023.csv" \
  -H "Authorization: Bearer $ADMIN_TOKEN" -H "Content-Type: text/csv" \
  --data-binary @생필품가격_20261023.csv
```

### 테스트

```bash
./gradlew build
```

## 문서

- [AGENTS.md](AGENTS.md): 코드를 쓸 때 지키는 규칙(모듈, DB 접근, 인증, 테스트, 주석)

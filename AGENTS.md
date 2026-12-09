# AGENTS.md

## 주석

기본은 주석을 달지 않는다. 지우면 다음 사람이 코드를 잘못 고칠 만한 이유가 있을 때만 한 줄로 단다. 그 내용이 README나 명세에 있으면 달지 않는다.

남기는 것:
- 코드만으로는 안 보이는 제약 (예: 쿼리 칼럼 별칭이 record 필드 이름과 같아야 함, enum 코드 값이 DB CHECK와 같아야 함)
- 일부러 다르게 한 이유 (예: 빈 catch, 자동 번호를 쓰지 않는 id, limit + 1 조회)
- 숫자 상수의 근거 (예: limit 최대 300)

쓰지 않는 것:
- 코드를 말로 다시 옮긴 설명 (메서드 이름, 쿼리, 테스트 이름으로 이미 보이는 것)
- API 명세에 있는 내용 (응답 필드 뜻, null 의미, 오류 코드)
- 작업 이력 (카드 번호, "M2-4에서 바꿈", 이전 구현)
- 뻔한 DTO·enum·getter의 Javadoc, 구분선, TODO

## 코드 스타일

- 삼항 연산자(`a ? b : c`)를 쓰지 않는다. `if`와 이른 `return`으로 나눈다.
- 이름은 무엇을 담는지 드러나게 짓는다. `row`, `rows`, `page`, `body`, `json`, `ex`, `e`, `gen`처럼 모양이나 줄임말만 있는 이름 대신 `fetchedItems`, `pageItems`, `responseBody`, `cursorJson`, `exception`처럼 쓴다. `id`처럼 뜻이 분명한 짧은 이름은 괜찮다.

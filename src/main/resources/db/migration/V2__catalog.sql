-- 카탈로그: 카테고리 > 품목 > 상품, 그리고 각 품목·상품이 어느 데이터 출처의 어떤 코드와 같은지 잇는 표.
-- Notion 「DB 테이블 설계」의 카탈로그 표와 같다.
-- 외래키는 넣지 않는다. 다른 테이블을 가리키는 칼럼에는 인덱스만 두고,
-- 가리키는 행이 없는 데이터는 카탈로그 적재 배치가 끝난 뒤 점검 쿼리로 찾는다.

-- 카테고리 (채소, 과일, 가공식품 등 9개). id는 ganeum-catalog가 정한 번호를 그대로 넣는다.
CREATE TABLE `category` (
  `id` BIGINT NOT NULL COMMENT '카탈로그 번호',
  `name` VARCHAR(20) NOT NULL COMMENT '이름',
  `chip_order` SMALLINT UNSIGNED NOT NULL COMMENT '칩 순서',
  `judge_source` VARCHAR(20) NOT NULL COMMENT '판정 출처',
  `retired` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '사용 중지',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_category_1` CHECK (judge_source IN ('KAMIS','CHAMGAGYEOK'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '카테고리';

-- 품목 (배추, 콩나물, 우유 등). 가격을 비교하는 단위다. id는 ganeum-catalog가 정한 번호를 그대로 넣는다.
CREATE TABLE `item` (
  `id` BIGINT NOT NULL COMMENT '카탈로그 번호',
  `category_id` BIGINT NOT NULL COMMENT '카테고리 id',
  `source_name` VARCHAR(50) NOT NULL COMMENT '카탈로그 원본 이름',
  `display_name` VARCHAR(50) NOT NULL COMMENT '화면 이름',
  `judge_source` VARCHAR(20) NOT NULL COMMENT '판정 출처',
  `compare_amount` DECIMAL(10,2) NOT NULL COMMENT '비교 기준 양 (100ml면 100)',
  `compare_unit` VARCHAR(4) NOT NULL COMMENT '비교 기준 단위',
  `compare_label` VARCHAR(20) NOT NULL COMMENT '비교 기준 표기 (100ml, 30구)',
  `standard_pack` VARCHAR(20) NULL COMMENT 'KAMIS 조사 규격',
  `icon_key` VARCHAR(30) NULL COMMENT '아이콘 키',
  `trend_source` VARCHAR(10) NOT NULL DEFAULT 'NONE' COMMENT '추이 그래프 출처',
  `retired` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '사용 중지',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_source_name` (`source_name`),
  KEY `idx_item_category` (`category_id`),
  CONSTRAINT `ck_item_1` CHECK (judge_source IN ('KAMIS','CHAMGAGYEOK')),
  CONSTRAINT `ck_item_2` CHECK (compare_unit IN ('G','KG','ML','L','EA','M')),
  CONSTRAINT `ck_item_3` CHECK (trend_source IN ('KAMIS','KOSIS','NONE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목';

-- 품목을 다른 이름으로도 찾게 하는 별칭 (달걀로 검색해도 계란이 나온다). 한 행이 (품목, 별칭) 한 쌍이다.
-- 같은 별칭이 여러 품목에 붙을 수 있다. 예를 들어 '세제'는 가루세제, 액체세제, 주방세제에 모두 붙는다.
CREATE TABLE `item_alias` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '별칭 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `alias` VARCHAR(30) NOT NULL COMMENT '별칭',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_alias` (`item_id`, `alias`),
  KEY `idx_item_alias_alias` (`alias`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목 별칭';

-- 상품 (CJ 행복한콩 콩나물 380g처럼 실제로 파는 물건). 품목 하나에 상품이 여러 개 있다.
-- 카탈로그 상품은 카탈로그 번호(1,000,000 미만)를 지정해서 넣고,
-- 서버가 온라인에서 찾아 등록하는 상품은 자동 번호로 1,000,000부터 받는다. 두 번호가 겹치지 않게 하려는 것이다.
CREATE TABLE `product` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '상품 번호',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `origin` VARCHAR(10) NOT NULL COMMENT '등록 경로',
  `source_key` VARCHAR(100) NULL COMMENT '카탈로그 키 (참가격:1395)',
  `name` VARCHAR(100) NOT NULL COMMENT '상품명',
  `clean_name` VARCHAR(100) NOT NULL COMMENT '비교용 이름 (공백·기호 제거)',
  `spec_label` VARCHAR(30) NOT NULL COMMENT '규격 표기 (120g×5개)',
  `amount` DECIMAL(10,2) NULL COMMENT '전체 용량 (120g×5개면 600)',
  `amount_unit` VARCHAR(4) NULL COMMENT '용량 단위',
  `pack_count` SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '묶음 개수 (120g×5개면 5)',
  `retired` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '사용 중지',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_source_key` (`source_key`),
  KEY `idx_product_item` (`item_id`),
  CONSTRAINT `ck_product_1` CHECK (origin IN ('CATALOG','ONLINE')),
  CONSTRAINT `ck_product_2` CHECK (amount_unit IS NULL OR amount_unit IN ('G','KG','ML','L','EA','M'))
) AUTO_INCREMENT = 1000000 ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '상품';

-- 품목이 각 데이터 출처에서 어떤 코드로 불리는지 잇는 표. 수집한 가격이 어느 품목의 것인지 찾을 때 쓴다.
-- 예: 배추 = KAMIS 200-211, 콩나물 = 참가격 소분류 030102005
CREATE TABLE `item_source_code` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '연결 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `source` VARCHAR(20) NOT NULL COMMENT '데이터 출처',
  `code` VARCHAR(30) NOT NULL COMMENT '출처의 품목 코드',
  `note` VARCHAR(100) NULL COMMENT '메모',
  `excluded_varieties` VARCHAR(100) NULL COMMENT '제외할 KAMIS 품종 (; 구분)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_source_code` (`item_id`, `source`, `code`),
  KEY `idx_item_source_code_code` (`source`, `code`),
  CONSTRAINT `ck_item_source_code_1` CHECK (source IN ('KAMIS','CHAMGAGYEOK','ONLINE','KOSIS'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목의 출처별 코드';

-- 상품이 각 데이터 출처에서 어떤 코드로 불리는지 잇는 표. 상품 하나에 여러 출처가 붙을 수 있다.
-- 예: CJ 행복한콩 콩나물(380g) = 참가격 상품 1395, 계란 등급란 = KAMIS 500-9903-21 + 등급 '등급란'
CREATE TABLE `product_source_code` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '연결 id',
  `product_id` BIGINT NOT NULL COMMENT '상품 id',
  `source` VARCHAR(20) NOT NULL COMMENT '데이터 출처',
  `code` VARCHAR(30) NOT NULL COMMENT '출처의 상품 코드',
  `grade` VARCHAR(20) NOT NULL DEFAULT '' COMMENT 'KAMIS 등급 (없으면 빈 문자열)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_source_code` (`product_id`, `source`, `code`, `grade`),
  KEY `idx_product_source_code_code` (`source`, `code`),
  CONSTRAINT `ck_product_source_code_1` CHECK (source IN ('KAMIS','CHAMGAGYEOK','ONLINE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '상품의 출처별 코드';

-- ganeum-catalog를 DB에 넣을 때마다 한 줄씩 남기는 기록. 추가만 하고 고치지 않는다.
-- 가장 최근 줄의 version을 앱에 X-Catalog-Version 헤더로 보내서, 앱이 카탈로그가 바뀌었는지 알게 한다.
CREATE TABLE `catalog_import` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '적재 id',
  `version` VARCHAR(40) NOT NULL COMMENT '카탈로그 커밋',
  `item_count` INT UNSIGNED NOT NULL COMMENT '품목 수',
  `product_count` INT UNSIGNED NOT NULL COMMENT '상품 수',
  `imported_at` DATETIME(3) NOT NULL COMMENT '적재 시각',
  PRIMARY KEY (`id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '카탈로그 적재 기록';

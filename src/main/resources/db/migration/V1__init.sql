SET NAMES utf8mb4;

-- 계정 (회원·비회원)
CREATE TABLE `account` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '계정 id',
  `kind` VARCHAR(10) NOT NULL COMMENT '종류',
  `plan` VARCHAR(10) NOT NULL DEFAULT 'FREE' COMMENT '요금제',
  `nickname` VARCHAR(12) NULL COMMENT '닉네임',
  `provider` VARCHAR(10) NULL COMMENT '제공자',
  `provider_subject` VARCHAR(255) NULL COMMENT '소셜 고유 id',
  `email` VARCHAR(320) NULL COMMENT '소셜이 준 이메일',
  `default_region` VARCHAR(10) NOT NULL DEFAULT 'NATIONAL' COMMENT '비교 기본값',
  `default_channel` VARCHAR(10) NOT NULL DEFAULT 'OFFLINE' COMMENT '비교 기본값',
  `default_period` VARCHAR(5) NOT NULL DEFAULT '3M' COMMENT '비교 기본값',
  `guest_token_hash` BINARY(32) NULL COMMENT '비회원 토큰의 SHA-256',
  `device_uuid` CHAR(36) NULL COMMENT '기기 UUID',
  `guest_expires_at` DATETIME(3) NULL COMMENT '비회원 토큰 만료 시각',
  `guest_turns_used` TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '비회원이 쓴 가느미 턴',
  `terms_agreed_at` DATETIME(3) NULL COMMENT '이용약관 동의 시각',
  `privacy_agreed_at` DATETIME(3) NULL COMMENT '개인정보 처리방침 동의 시각',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  `joined_at` DATETIME(3) NULL COMMENT '가입 시각',
  `updated_at` DATETIME(3) NOT NULL COMMENT '마지막으로 바꾼 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account_social` (`provider`, `provider_subject`),
  UNIQUE KEY `uk_account_guest_token` (`guest_token_hash`),
  CONSTRAINT `ck_account_1` CHECK (kind IN ('GUEST','MEMBER')),
  CONSTRAINT `ck_account_2` CHECK (plan IN ('FREE','PREMIUM')),
  CONSTRAINT `ck_account_3` CHECK (provider IS NULL OR provider IN ('KAKAO','GOOGLE','APPLE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '계정 (회원·비회원)';

-- refresh 토큰
CREATE TABLE `refresh_token` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'refresh 토큰 id',
  `account_id` BIGINT NOT NULL COMMENT '회원',
  `token_hash` BINARY(32) NOT NULL COMMENT '토큰의 SHA-256',
  `family_id` BINARY(16) NOT NULL COMMENT '한 번의 로그인에서 이어진 토큰 묶음',
  `expires_at` DATETIME(3) NOT NULL COMMENT '만료 시각',
  `used_at` DATETIME(3) NULL COMMENT '새 토큰으로 바꾼 시각',
  `revoked_at` DATETIME(3) NULL COMMENT '로그아웃·탈취 감지로 폐기한 시각',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refresh_token_hash` (`token_hash`),
  KEY `idx_refresh_token_family` (`family_id`),
  KEY `idx_refresh_token_expires` (`expires_at`),
  KEY `idx_refresh_token_account` (`account_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'refresh 토큰';

-- 하루 사용량
CREATE TABLE `daily_usage` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '하루 사용량 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 (회원·비회원) id',
  `usage_date` DATE NOT NULL COMMENT '한국 날짜',
  `kind` VARCHAR(20) NOT NULL COMMENT '종류',
  `used` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '그날 쓴 횟수',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_daily_usage` (`account_id`, `usage_date`, `kind`),
  CONSTRAINT `ck_daily_usage_1` CHECK (kind IN ('GANEUMI_TURN','PRICE_CHECK'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '하루 사용량';

-- 중복 요청 키
CREATE TABLE `idempotency_key` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '중복 요청 키 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 (회원·비회원) id',
  `idem_key` VARCHAR(100) NOT NULL COMMENT '앱이 만든 키',
  `endpoint` VARCHAR(40) NOT NULL COMMENT '처음 받은 API',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_idempotency_key` (`account_id`, `idem_key`),
  KEY `idx_idempotency_key_created` (`created_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '중복 요청 키';

-- 카테고리
CREATE TABLE `category` (
  `id` BIGINT NOT NULL COMMENT '카탈로그 id',
  `name` VARCHAR(20) NOT NULL COMMENT '채소, 가공식품 …',
  `chip_order` SMALLINT UNSIGNED NOT NULL COMMENT '품목 탭 칩 순서',
  `judge_source` VARCHAR(20) NOT NULL COMMENT '판정 원천',
  `retired` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '사용 중지',
  PRIMARY KEY (`id`),
  CONSTRAINT `ck_category_1` CHECK (judge_source IN ('KAMIS','CHAMGAGYEOK'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '카테고리';

-- 품목
CREATE TABLE `item` (
  `id` BIGINT NOT NULL COMMENT '카탈로그 id',
  `category_id` BIGINT NOT NULL COMMENT '카테고리 id',
  `source_name` VARCHAR(50) NOT NULL COMMENT '원본 이름',
  `display_name` VARCHAR(50) NOT NULL COMMENT '화면용 이름',
  `judge_source` VARCHAR(20) NOT NULL COMMENT '판정 원천',
  `compare_amount` DECIMAL(10,2) NOT NULL COMMENT '비교 단위의 양',
  `compare_unit` VARCHAR(4) NOT NULL COMMENT '비교 단위',
  `compare_label` VARCHAR(20) NOT NULL COMMENT '화면 표기',
  `standard_pack` VARCHAR(20) NULL COMMENT '표준 규격',
  `icon_key` VARCHAR(30) NULL COMMENT '앱 아이콘 키',
  `trend_source` VARCHAR(10) NOT NULL DEFAULT 'NONE' COMMENT '추이 그래프',
  `retired` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '사용 중지',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_source_name` (`source_name`),
  KEY `idx_item_category` (`category_id`),
  CONSTRAINT `ck_item_1` CHECK (judge_source IN ('KAMIS','CHAMGAGYEOK')),
  CONSTRAINT `ck_item_2` CHECK (compare_unit IN ('G','KG','ML','L','EA','M')),
  CONSTRAINT `ck_item_3` CHECK (trend_source IN ('KAMIS','KOSIS','NONE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목';

-- 품목 별칭
CREATE TABLE `item_alias` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '품목 별칭 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `alias` VARCHAR(30) NOT NULL COMMENT '별칭',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_alias` (`item_id`, `alias`),
  KEY `idx_item_alias_alias` (`alias`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목 별칭';

-- 상품
CREATE TABLE `product` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '상품 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `origin` VARCHAR(10) NOT NULL COMMENT '등록 경로 CATALOG · ONLINE',
  `source_key` VARCHAR(100) NULL COMMENT '카탈로그 원천_키',
  `name` VARCHAR(100) NOT NULL COMMENT '화면에 보이는 상품명',
  `clean_name` VARCHAR(100) NOT NULL COMMENT '정리한 이름',
  `spec_label` VARCHAR(30) NOT NULL COMMENT '규격 표기',
  `amount` DECIMAL(10,2) NULL COMMENT '한 묶음 전체 용량',
  `amount_unit` VARCHAR(4) NULL COMMENT '용량 단위',
  `pack_count` SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '묶음 수',
  `retired` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '사용 중지',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_source_key` (`source_key`),
  KEY `idx_product_item` (`item_id`),
  CONSTRAINT `ck_product_1` CHECK (origin IN ('CATALOG','ONLINE')),
  CONSTRAINT `ck_product_2` CHECK (amount_unit IS NULL OR amount_unit IN ('G','KG','ML','L','EA','M'))
) AUTO_INCREMENT = 1000000 ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '상품';

-- 품목 ↔ 원천 코드
CREATE TABLE `item_source_code` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '품목 ↔ 원천 코드 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `source` VARCHAR(20) NOT NULL COMMENT '원천',
  `code` VARCHAR(30) NOT NULL COMMENT '원천 코드',
  `note` VARCHAR(100) NULL COMMENT '비고',
  `excluded_varieties` VARCHAR(100) NULL COMMENT '제외 품종',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_source_code` (`item_id`, `source`, `code`),
  KEY `idx_item_source_code_code` (`source`, `code`),
  CONSTRAINT `ck_item_source_code_1` CHECK (source IN ('KAMIS','CHAMGAGYEOK','ONLINE','KOSIS'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목 ↔ 원천 코드';

-- 상품 ↔ 원천 코드
CREATE TABLE `product_source_code` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '상품 ↔ 원천 코드 id',
  `product_id` BIGINT NOT NULL COMMENT '상품 id',
  `source` VARCHAR(20) NOT NULL COMMENT '원천',
  `code` VARCHAR(30) NOT NULL COMMENT '원천 코드',
  `grade` VARCHAR(20) NOT NULL DEFAULT '' COMMENT '등급',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_source_code` (`product_id`, `source`, `code`, `grade`),
  KEY `idx_product_source_code_code` (`source`, `code`),
  CONSTRAINT `ck_product_source_code_1` CHECK (source IN ('KAMIS','CHAMGAGYEOK','ONLINE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '상품 ↔ 원천 코드';

-- 카탈로그 적재 기록
CREATE TABLE `catalog_import` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '카탈로그 적재 기록 id',
  `version` VARCHAR(40) NOT NULL COMMENT 'ganeum-catalog 커밋',
  `item_count` INT UNSIGNED NOT NULL COMMENT '사용 중인 품목 수',
  `product_count` INT UNSIGNED NOT NULL COMMENT '사용 중인 상품 수',
  `imported_at` DATETIME(3) NOT NULL COMMENT '적재 시각',
  PRIMARY KEY (`id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '카탈로그 적재 기록';

-- 수집 회차
CREATE TABLE `source_fetch` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '수집 회차 id',
  `source` VARCHAR(30) NOT NULL COMMENT '원천',
  `params` JSON NOT NULL COMMENT '요청 조건',
  `status` VARCHAR(10) NOT NULL COMMENT '상태',
  `row_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '적재한 행 수',
  `skipped_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '이미 있거나 이을 수 없어 넣지 않은 행 수',
  `error` VARCHAR(1000) NULL COMMENT '실패 이유',
  `started_at` DATETIME(3) NOT NULL COMMENT '시작 시각',
  `finished_at` DATETIME(3) NULL COMMENT '끝난 시각',
  PRIMARY KEY (`id`),
  KEY `idx_source_fetch_source` (`source`, `started_at`),
  CONSTRAINT `ck_source_fetch_1` CHECK (status IN ('RUNNING','SUCCEEDED','FAILED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '수집 회차';

-- KAMIS 소매가격
CREATE TABLE `kamis_price` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'KAMIS 소매가격 id',
  `source_fetch_id` BIGINT NOT NULL COMMENT '수집 회차 id',
  `survey_date` DATE NOT NULL COMMENT 'exmn_ymd 조사일',
  `category_code` VARCHAR(3) NOT NULL COMMENT 'ctgry_cd 부류',
  `item_code` VARCHAR(4) NOT NULL COMMENT '품목 코드',
  `item_name` VARCHAR(40) NOT NULL COMMENT 'item_nm 품목 이름',
  `variety_code` VARCHAR(3) NOT NULL COMMENT 'vrty_cd 품종',
  `variety_name` VARCHAR(40) NOT NULL COMMENT 'vrty_nm',
  `grade_code` VARCHAR(3) NOT NULL COMMENT 'grd_cd 등급',
  `grade_name` VARCHAR(20) NOT NULL COMMENT 'grd_nm',
  `region_code` VARCHAR(4) NOT NULL COMMENT '지역 코드',
  `region_name` VARCHAR(20) NOT NULL COMMENT 'sgg_nm 지역 이름',
  `market_code` VARCHAR(6) NOT NULL DEFAULT '' COMMENT 'mrkt_cd 시장',
  `market_name` VARCHAR(40) NOT NULL DEFAULT '' COMMENT 'mrkt_nm 시장 이름',
  `unit_size` DECIMAL(10,2) NOT NULL COMMENT 'unit_sz 조사 단위 양',
  `unit` VARCHAR(10) NOT NULL COMMENT 'unit 조사 단위',
  `price` INT UNSIGNED NOT NULL COMMENT 'exmn_dd_prc 조사 가격',
  `converted_price` INT UNSIGNED NULL COMMENT 'exmn_dd_cnvs_prc 환산 가격',
  `registered_at` DATETIME(3) NULL COMMENT 'orgnl_reg_dt 출처 등록 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_kamis_price` (`survey_date`, `item_code`, `variety_code`, `grade_code`, `region_code`, `market_code`),
  KEY `idx_kamis_price_item` (`item_code`, `survey_date`),
  KEY `idx_kamis_price_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'KAMIS 소매가격';

-- 참가격 상품 정보
CREATE TABLE `chamgagyeok_good` (
  `good_id` BIGINT NOT NULL COMMENT '참가격 goodId',
  `name` VARCHAR(100) NOT NULL COMMENT '상품명',
  `sub_class_code` VARCHAR(9) NOT NULL COMMENT '소분류 코드',
  `amount` DECIMAL(10,2) NULL COMMENT '용량',
  `amount_unit` VARCHAR(5) NULL COMMENT '용량 단위',
  `maker_code` VARCHAR(20) NULL COMMENT '제조사 코드',
  `source_fetch_id` BIGINT NOT NULL COMMENT '마지막으로 받은 회차',
  `updated_at` DATETIME(3) NOT NULL COMMENT '마지막으로 바꾼 시각',
  PRIMARY KEY (`good_id`),
  KEY `idx_chamgagyeok_good_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '참가격 상품 정보';

-- 참가격 매장
CREATE TABLE `chamgagyeok_store` (
  `entp_id` BIGINT NOT NULL COMMENT '참가격 판매점 id',
  `name` VARCHAR(60) NOT NULL COMMENT '매장명',
  `store_type` VARCHAR(20) NULL COMMENT '매장 종류',
  `address` VARCHAR(200) NULL COMMENT '주소',
  `sido_code` CHAR(2) NULL COMMENT '시도 코드',
  `sgg_code` CHAR(5) NULL COMMENT '시군구 코드',
  `source_fetch_id` BIGINT NOT NULL COMMENT '마지막으로 받은 회차',
  `updated_at` DATETIME(3) NOT NULL COMMENT '마지막으로 바꾼 시각',
  PRIMARY KEY (`entp_id`),
  KEY `idx_chamgagyeok_store_sido` (`sido_code`),
  KEY `idx_chamgagyeok_store_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '참가격 매장';

-- 참가격 매장 가격
CREATE TABLE `chamgagyeok_price` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '참가격 매장 가격 id',
  `source_fetch_id` BIGINT NOT NULL COMMENT '수집 회차 id',
  `survey_date` DATE NOT NULL COMMENT 'goodInspectDay 조사일',
  `good_id` BIGINT NOT NULL COMMENT 'goodId',
  `entp_id` BIGINT NOT NULL COMMENT 'entpId',
  `price` INT UNSIGNED NOT NULL COMMENT 'goodPrice',
  `discounted` BOOLEAN NOT NULL COMMENT 'goodDcYn · CSV 세일여부',
  `plus_one` BOOLEAN NOT NULL COMMENT 'plusoneYn · CSV 원플러스원',
  `discount_start` DATE NULL COMMENT 'goodDcStartDay',
  `discount_end` DATE NULL COMMENT 'goodDcEndDay',
  `input_at` DATETIME(3) NULL COMMENT 'inputDttm 출처 입력 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chamgagyeok_price` (`survey_date`, `good_id`, `entp_id`),
  KEY `idx_chamgagyeok_price_good` (`good_id`, `survey_date`),
  KEY `idx_chamgagyeok_price_entp` (`entp_id`),
  KEY `idx_chamgagyeok_price_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '참가격 매장 가격';

-- 온라인 판매글
CREATE TABLE `online_listing` (
  `pi` BIGINT NOT NULL COMMENT '온라인 상품 id',
  `name` VARCHAR(300) NOT NULL COMMENT 'pn 가장 최근 상품명',
  `parsed_amount` DECIMAL(10,2) NULL COMMENT '이름에서 읽은 한 개 용량',
  `parsed_unit` VARCHAR(4) NULL COMMENT '읽은 단위',
  `parsed_pack` SMALLINT UNSIGNED NULL COMMENT '이름에서 읽은 묶음 수',
  `excluded_reason` VARCHAR(20) NULL COMMENT '등록하지 않는 이유',
  `first_seen` DATE NOT NULL COMMENT '처음 나온 가격일',
  `last_seen` DATE NOT NULL COMMENT '마지막으로 나온 가격일',
  `updated_at` DATETIME(3) NOT NULL COMMENT '마지막으로 바꾼 시각',
  PRIMARY KEY (`pi`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '온라인 판매글';

-- 온라인 판매글 ↔ 온라인 품목
CREATE TABLE `online_listing_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '온라인 판매글 ↔ 온라인 품목 id',
  `pi` BIGINT NOT NULL COMMENT '온라인 상품 id',
  `item_code` VARCHAR(6) NOT NULL COMMENT '온라인 품목 코드',
  `first_seen` DATE NOT NULL COMMENT '이 품목에서 처음 나온 가격일',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_online_listing_item` (`pi`, `item_code`),
  KEY `idx_online_listing_item_code` (`item_code`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '온라인 판매글 ↔ 온라인 품목';

-- 온라인 가격
CREATE TABLE `online_price` (
  `pi` BIGINT NOT NULL COMMENT '온라인 상품 id',
  `price_date` DATE NOT NULL COMMENT 'sd 가격일',
  `sale_price` INT UNSIGNED NOT NULL COMMENT 'sp 할인 전 판매가',
  `discount_price` INT UNSIGNED NOT NULL COMMENT 'dp 할인을 적용한 가격',
  `source_fetch_id` BIGINT NOT NULL COMMENT '받은 회차',
  PRIMARY KEY (`pi`, `price_date`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '온라인 가격';

-- KOSIS 품목별 물가지수
CREATE TABLE `kosis_index` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'KOSIS 품목별 물가지수 id',
  `source_fetch_id` BIGINT NOT NULL COMMENT '수집 회차 id',
  `item_code` VARCHAR(12) NOT NULL COMMENT 'KOSIS 품목 코드',
  `region_code` VARCHAR(5) NOT NULL COMMENT '지역 코드',
  `month` DATE NOT NULL COMMENT '기준월의 1일',
  `value` DECIMAL(8,2) NOT NULL COMMENT '값',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_kosis_index` (`item_code`, `region_code`, `month`),
  KEY `idx_kosis_index_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'KOSIS 품목별 물가지수';

-- 상품 기준가
CREATE TABLE `product_reference` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '상품 기준가 id',
  `product_id` BIGINT NOT NULL COMMENT '상품 id',
  `source` VARCHAR(20) NOT NULL COMMENT '원천',
  `region_code` VARCHAR(10) NOT NULL COMMENT '지역 코드',
  `as_of` DATE NOT NULL COMMENT '조사일',
  `basis_kind` VARCHAR(15) NOT NULL COMMENT '기준값 종류',
  `price` INT UNSIGNED NOT NULL COMMENT '판매가 기준값',
  `unit_price` DECIMAL(12,2) NOT NULL COMMENT '품목 비교 단위당 기준값',
  `min_price` INT UNSIGNED NULL COMMENT '판매가 최저',
  `max_price` INT UNSIGNED NULL COMMENT '판매가 최고',
  `sample_kind` VARCHAR(10) NOT NULL COMMENT '표본 종류',
  `sample_count` INT UNSIGNED NOT NULL COMMENT '표본 수',
  `few_samples` BOOLEAN NOT NULL COMMENT '표본 적음',
  `computed_at` DATETIME(3) NOT NULL COMMENT '계산 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_reference` (`product_id`, `source`, `region_code`, `as_of`),
  CONSTRAINT `ck_product_reference_1` CHECK (source IN ('CHAMGAGYEOK','ONLINE','KAMIS')),
  CONSTRAINT `ck_product_reference_2` CHECK (basis_kind IN ('MEDIAN','SURVEY_AVG')),
  CONSTRAINT `ck_product_reference_3` CHECK (sample_kind IN ('STORES','POSTS','MARKETS'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '상품 기준가';

-- 품목 기준가·범위
CREATE TABLE `item_reference` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '품목 기준가·범위 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `kind` VARCHAR(10) NOT NULL COMMENT '기준 종류',
  `source` VARCHAR(20) NOT NULL COMMENT '원천',
  `region_code` VARCHAR(10) NOT NULL COMMENT '지역 코드',
  `as_of` DATE NOT NULL COMMENT '조사일',
  `price` INT UNSIGNED NULL COMMENT '기준가',
  `unit_price` DECIMAL(12,2) NULL COMMENT '단위 기준가',
  `low_unit_price` DECIMAL(12,2) NULL COMMENT '범위 아래 단위가격',
  `high_unit_price` DECIMAL(12,2) NULL COMMENT '범위 위 단위가격',
  `sample_kind` VARCHAR(10) NOT NULL COMMENT '표본 종류',
  `sample_count` INT UNSIGNED NOT NULL COMMENT '표본 수',
  `computed_at` DATETIME(3) NOT NULL COMMENT '계산 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_reference` (`item_id`, `kind`, `source`, `region_code`, `as_of`),
  CONSTRAINT `ck_item_reference_1` CHECK (kind IN ('PRICE','RANGE')),
  CONSTRAINT `ck_item_reference_2` CHECK (source IN ('KAMIS','CHAMGAGYEOK','ONLINE')),
  CONSTRAINT `ck_item_reference_3` CHECK (sample_kind IN ('MARKETS','STORES','PRODUCTS'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목 기준가·범위';

-- 품목 추이
CREATE TABLE `item_trend_point` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '품목 추이 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `source` VARCHAR(10) NOT NULL COMMENT '원천',
  `region_code` VARCHAR(10) NOT NULL COMMENT '지역 코드',
  `point_date` DATE NOT NULL COMMENT '날짜',
  `value` DECIMAL(12,2) NOT NULL COMMENT '값',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_trend_point` (`item_id`, `source`, `region_code`, `point_date`),
  CONSTRAINT `ck_item_trend_point_1` CHECK (source IN ('KAMIS','KOSIS'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목 추이';

-- 홈 시세 순위
CREATE TABLE `home_market_rank` (
  `as_of` DATE NOT NULL COMMENT '계산한 날',
  `rank_no` TINYINT UNSIGNED NOT NULL COMMENT '순위',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `product_id` BIGINT NULL COMMENT '상품으로 보여 줄 때',
  `label` VARCHAR(50) NOT NULL COMMENT '보일 이름',
  `price` INT UNSIGNED NOT NULL COMMENT '시세',
  `unit_label` VARCHAR(20) NOT NULL COMMENT '/30구',
  `change_pct` DECIMAL(5,1) NOT NULL COMMENT '지난주 대비 %',
  `basis_as_of` DATE NOT NULL COMMENT '시세 조사일',
  `computed_at` DATETIME(3) NOT NULL COMMENT '계산 시각',
  PRIMARY KEY (`as_of`, `rank_no`),
  KEY `idx_home_market_rank_item` (`item_id`),
  KEY `idx_home_market_rank_product` (`product_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '홈 시세 순위';

-- 판정
CREATE TABLE `price_check` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '판정 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 (회원·비회원) id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `product_id` BIGINT NULL COMMENT '상품을 안 골랐으면 비어 있어요',
  `conversation_id` BIGINT NULL COMMENT '가느미 대화에서 나온 판정',
  `via` VARCHAR(10) NOT NULL COMMENT '입력 경로',
  `not_listed` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '「목록에 없어요」를 골랐음',
  `record_name` VARCHAR(60) NULL COMMENT '목록에 없는 상품의 정리한 이름',
  `input_price` INT UNSIGNED NOT NULL COMMENT '입력한 총액',
  `price_label` VARCHAR(10) NOT NULL COMMENT '가격 종류',
  `size_amount` DECIMAL(10,2) NULL COMMENT '한 개 크기',
  `size_unit` VARCHAR(4) NULL COMMENT '크기 단위',
  `quantity` SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '묶음 수',
  `status` VARCHAR(20) NOT NULL COMMENT '상태',
  `primary_source` VARCHAR(20) NOT NULL COMMENT '기본 원천',
  `verdict` VARCHAR(10) NOT NULL COMMENT '판정',
  `unit_label` VARCHAR(20) NOT NULL COMMENT '비교 단위',
  `user_unit_price` DECIMAL(12,2) NOT NULL COMMENT '입력한 가격의 단위가격',
  `basis_unit_price` DECIMAL(12,2) NULL COMMENT '기본 원천 기준 단위가격',
  `result` JSON NOT NULL COMMENT '응답 스냅샷',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  KEY `idx_price_check_account` (`account_id`, `id`),
  KEY `idx_price_check_item` (`item_id`, `created_at`),
  KEY `idx_price_check_conversation` (`conversation_id`),
  KEY `idx_price_check_product` (`product_id`),
  CONSTRAINT `ck_price_check_1` CHECK (via IN ('DIRECT','GANEUMI')),
  CONSTRAINT `ck_price_check_2` CHECK (status IN ('JUDGED','JUDGED_REFERENCE')),
  CONSTRAINT `ck_price_check_3` CHECK (price_label IN ('REGULAR','SALE','MEMBER')),
  CONSTRAINT `ck_price_check_4` CHECK (verdict IN ('CHEAP','NORMAL','EXPENSIVE','REFERENCE')),
  CONSTRAINT `ck_price_check_5` CHECK (size_unit IS NULL OR size_unit IN ('G','KG','ML','L','EA','M'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '판정';

-- 되묻기·확인 토큰
CREATE TABLE `choice_token` (
  `token_hash` BINARY(32) NOT NULL COMMENT '토큰의 SHA-256',
  `kind` VARCHAR(10) NOT NULL COMMENT '종류',
  `account_id` BIGINT NOT NULL COMMENT '계정 (회원·비회원) id',
  `conversation_id` BIGINT NULL COMMENT '가느미에서 만든 토큰',
  `state` JSON NOT NULL COMMENT '토큰 상태',
  `expires_at` DATETIME(3) NOT NULL COMMENT '만료 시각',
  `used_at` DATETIME(3) NULL COMMENT '쓴 시각',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`token_hash`),
  KEY `idx_choice_token_expires` (`expires_at`),
  KEY `idx_choice_token_account` (`account_id`),
  KEY `idx_choice_token_conversation` (`conversation_id`),
  CONSTRAINT `ck_choice_token_1` CHECK (kind IN ('CHOICE','CONFIRM'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '되묻기·확인 토큰';

-- 구매 기록
CREATE TABLE `purchase` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '구매 기록 id',
  `price_check_id` BIGINT NULL COMMENT '붙은 판정',
  `account_id` BIGINT NULL COMMENT '산 사람',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `product_id` BIGINT NULL COMMENT '상품 id',
  `record_name` VARCHAR(60) NULL COMMENT '목록에 없는 상품의 정리한 이름',
  `size_amount` DECIMAL(10,2) NOT NULL COMMENT '산 것 한 개 크기',
  `size_unit` VARCHAR(4) NOT NULL COMMENT '크기 단위',
  `quantity` SMALLINT UNSIGNED NOT NULL COMMENT '산 개수',
  `total_price` INT UNSIGNED NOT NULL COMMENT '낸 총액',
  `unit_price` DECIMAL(12,2) NOT NULL COMMENT '산 단위가격',
  `purchased_on` DATE NOT NULL COMMENT '산 날',
  `store_type` VARCHAR(15) NULL COMMENT '매장 종류',
  `region_code` CHAR(5) NULL COMMENT '지역 코드',
  `saved_amount` INT UNSIGNED NOT NULL COMMENT '판정 당시 기준가보다 아낀 돈',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  `updated_at` DATETIME(3) NOT NULL COMMENT '마지막으로 바꾼 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_purchase_price_check` (`price_check_id`),
  KEY `idx_purchase_account` (`account_id`, `purchased_on`),
  KEY `idx_purchase_product` (`product_id`, `purchased_on`),
  KEY `idx_purchase_record` (`item_id`, `record_name`, `purchased_on`),
  CONSTRAINT `ck_purchase_1` CHECK (size_unit IN ('G','KG','ML','L','EA','M')),
  CONSTRAINT `ck_purchase_2` CHECK (store_type IS NULL OR store_type IN ('MART','SUPERMARKET','CONVENIENCE','TRADITIONAL','ONLINE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '구매 기록';

-- 즐겨찾기
CREATE TABLE `favorite` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '즐겨찾기 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 (회원·비회원) id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `product_id` BIGINT NULL COMMENT '품목만 저장했으면 비어 있어요',
  `product_key` BIGINT AS (IFNULL(product_id, 0)) STORED COMMENT '유일 키용 생성 칼럼',
  `size_amount` DECIMAL(10,2) NOT NULL COMMENT '크기',
  `size_unit` VARCHAR(4) NOT NULL COMMENT '크기 단위',
  `quantity` SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '묶음 수',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_favorite` (`account_id`, `item_id`, `product_key`, `size_amount`, `size_unit`, `quantity`),
  KEY `idx_favorite_item` (`item_id`),
  KEY `idx_favorite_product` (`product_id`),
  CONSTRAINT `ck_favorite_1` CHECK (size_unit IN ('G','KG','ML','L','EA','M'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '즐겨찾기';

-- 쿠팡 링크 캐시
CREATE TABLE `partner_link_cache` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '쿠팡 링크 캐시 id',
  `cache_key` VARCHAR(200) NOT NULL COMMENT '캐시 키',
  `provider` VARCHAR(10) NOT NULL DEFAULT 'COUPANG' COMMENT '제공자',
  `url` VARCHAR(500) NOT NULL COMMENT '파트너스 링크',
  `match_info` JSON NULL COMMENT '같은 상품·규격일 때만',
  `fetched_at` DATETIME(3) NOT NULL COMMENT '받은 시각',
  `expires_at` DATETIME(3) NOT NULL COMMENT '만료 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_partner_link_cache` (`cache_key`),
  KEY `idx_partner_link_cache_expires` (`expires_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '쿠팡 링크 캐시';

-- 대화
CREATE TABLE `conversation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '대화 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 (회원·비회원) id',
  `saved` BOOLEAN NOT NULL COMMENT '턴을 저장하는지',
  `title` VARCHAR(100) NULL COMMENT '첫 판정 상품·가격',
  `last_verdict` VARCHAR(10) NULL COMMENT '마지막 판정',
  `context` JSON NULL COMMENT '맥락 슬롯',
  `imported` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '기기에서 옮긴 대화',
  `turn_count` SMALLINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '턴 수',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  `updated_at` DATETIME(3) NOT NULL COMMENT '마지막으로 바꾼 시각',
  `expires_at` DATETIME(3) NOT NULL COMMENT '만료 시각',
  PRIMARY KEY (`id`),
  KEY `idx_conversation_account` (`account_id`, `updated_at`),
  KEY `idx_conversation_expires` (`expires_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '대화';

-- 대화 턴
CREATE TABLE `conversation_turn` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '턴 id',
  `conversation_id` BIGINT NOT NULL COMMENT '대화 id',
  `role` VARCHAR(10) NOT NULL COMMENT '말한 쪽',
  `text` VARCHAR(1000) NOT NULL COMMENT '사용자 말 또는 가느미 문장',
  `input_path` VARCHAR(10) NULL COMMENT '입력 경로',
  `tool` VARCHAR(20) NULL COMMENT '고른 도구',
  `cards` JSON NULL COMMENT '카드',
  `fallback` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '규칙 답변 여부',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  KEY `idx_conversation_turn_conversation` (`conversation_id`, `id`),
  CONSTRAINT `ck_conversation_turn_1` CHECK (role IN ('USER','GANEUMI')),
  CONSTRAINT `ck_conversation_turn_2` CHECK (input_path IS NULL OR input_path IN ('TEXT','VOICE','PRICE_TAG'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '대화 턴';

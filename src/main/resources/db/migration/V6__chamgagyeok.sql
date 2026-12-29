-- 수집 회차: 배치가 출처를 한 번 수집할 때마다 한 행을 남긴다. 가격 행은 자기를 넣은 회차를 가리킨다.
CREATE TABLE `source_fetch` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '수집 회차 id',
  `source` VARCHAR(30) NOT NULL COMMENT '출처',
  `params` JSON NOT NULL COMMENT '요청 조건 (조사일 범위 등)',
  `status` VARCHAR(10) NOT NULL COMMENT '상태',
  `row_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '새로 넣은 행 수',
  `skipped_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '이미 있거나 이을 수 없어 넣지 않은 행 수',
  `error` VARCHAR(1000) NULL COMMENT '실패 이유',
  `started_at` DATETIME(3) NOT NULL COMMENT '시작 시각',
  `finished_at` DATETIME(3) NULL COMMENT '끝난 시각',
  -- 수집하는 동안에만 값이 있다. NULL은 겹쳐도 되므로, 아래 유일 키가 출처마다 수집을 하나만 허용한다.
  `running_source` VARCHAR(30) GENERATED ALWAYS AS (IF(`status` = 'RUNNING', `source`, NULL)) STORED COMMENT '수집 중인 출처',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_fetch_running` (`running_source`),
  KEY `idx_source_fetch_source` (`source`, `started_at`),
  CONSTRAINT `ck_source_fetch_1` CHECK (status IN ('RUNNING','SUCCEEDED','FAILED')),
  CONSTRAINT `ck_source_fetch_2` CHECK (source IN ('KAMIS_RETAIL','CHAMGAGYEOK_PRICE','CHAMGAGYEOK_CSV','CHAMGAGYEOK_GOOD','CHAMGAGYEOK_STORE','ONLINE_PRICE','KOSIS_INDEX'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '수집 회차';

-- 참가격 상품 사전. 출처가 정보를 바꾸면 최신 값으로 덮어쓴다.
CREATE TABLE `chamgagyeok_good` (
  `good_id` BIGINT NOT NULL COMMENT '참가격 goodId',
  `name` VARCHAR(100) NOT NULL COMMENT '상품명',
  `sub_class_code` VARCHAR(9) NOT NULL COMMENT '소분류 코드',
  `amount` DECIMAL(10,2) NULL COMMENT '전체 용량',
  `amount_unit` VARCHAR(5) NULL COMMENT '용량 단위 코드 (G, ML, EA 등)',
  `maker_code` VARCHAR(20) NULL COMMENT '제조사 코드',
  `source_fetch_id` BIGINT NOT NULL COMMENT '마지막으로 받은 회차 id',
  `updated_at` DATETIME(3) NOT NULL COMMENT '마지막 수정 시각',
  PRIMARY KEY (`good_id`),
  KEY `idx_chamgagyeok_good_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '참가격 상품 정보';

-- 참가격 매장 사전. 출처가 정보를 바꾸면 최신 값으로 덮어쓴다.
CREATE TABLE `chamgagyeok_store` (
  `entp_id` BIGINT NOT NULL COMMENT '참가격 판매점 id',
  `name` VARCHAR(60) NOT NULL COMMENT '매장명',
  `store_type` VARCHAR(20) NULL COMMENT '업태 (대형마트, 슈퍼마켓 등)',
  `address` VARCHAR(200) NULL COMMENT '주소',
  `sido_code` CHAR(2) NULL COMMENT '행정구역 시도 코드 (서울 11)',
  `area_code` VARCHAR(9) NULL COMMENT '참가격 시군구 코드',
  `source_fetch_id` BIGINT NOT NULL COMMENT '마지막으로 받은 회차 id',
  `updated_at` DATETIME(3) NOT NULL COMMENT '마지막 수정 시각',
  PRIMARY KEY (`entp_id`),
  KEY `idx_chamgagyeok_store_sido` (`sido_code`),
  KEY `idx_chamgagyeok_store_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '참가격 매장';

-- 참가격 매장 가격. 원본이라 추가만 하고 고치지 않는다.
CREATE TABLE `chamgagyeok_price` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '참가격 매장 가격 id',
  `source_fetch_id` BIGINT NOT NULL COMMENT '수집 회차 id',
  `survey_date` DATE NOT NULL COMMENT '조사일',
  `good_id` BIGINT NOT NULL COMMENT '참가격 goodId',
  `entp_id` BIGINT NOT NULL COMMENT '참가격 판매점 id',
  `price` INT UNSIGNED NOT NULL COMMENT '가격 (원)',
  `discounted` BOOLEAN NOT NULL COMMENT '세일 여부',
  `plus_one` BOOLEAN NOT NULL COMMENT '1+1 여부',
  `discount_start` DATE NULL COMMENT '세일 시작일',
  `discount_end` DATE NULL COMMENT '세일 종료일',
  `input_at` DATETIME(3) NULL COMMENT '출처 입력 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chamgagyeok_price` (`survey_date`, `good_id`, `entp_id`),
  KEY `idx_chamgagyeok_price_good` (`good_id`, `survey_date`),
  KEY `idx_chamgagyeok_price_entp` (`entp_id`),
  KEY `idx_chamgagyeok_price_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '참가격 매장 가격';

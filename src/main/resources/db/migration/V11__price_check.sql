CREATE TABLE `price_check` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '판정 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `product_id` BIGINT NULL COMMENT '상품 id (고르지 않으면 없음)',
  `conversation_id` BIGINT NULL COMMENT '판정이 나온 가느미 대화 id',
  `via` VARCHAR(10) NOT NULL COMMENT '판정한 곳',
  `not_listed` BOOLEAN NOT NULL DEFAULT FALSE COMMENT '「목록에 없어요」를 골랐는지',
  `record_name` VARCHAR(60) NULL COMMENT '목록에 없는 상품의 비교용 이름',
  `input_price` INT UNSIGNED NOT NULL COMMENT '입력한 총액 (원)',
  `price_label` VARCHAR(10) NOT NULL COMMENT '가격 종류',
  `size_amount` DECIMAL(10,2) NULL COMMENT '한 개 크기',
  `size_unit` VARCHAR(4) NULL COMMENT '한 개 크기의 단위',
  `quantity` SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '묶음 수',
  `status` VARCHAR(20) NOT NULL COMMENT '판정 종류',
  `primary_source` VARCHAR(20) NOT NULL COMMENT '기본 원천',
  `verdict` VARCHAR(10) NOT NULL COMMENT '기본 원천의 판정',
  `unit_label` VARCHAR(20) NOT NULL COMMENT '비교 단위 (100ml당)',
  `user_unit_price` DECIMAL(12,2) NOT NULL COMMENT '입력한 가격의 단위가격',
  `basis_unit_price` DECIMAL(12,2) NULL COMMENT '기본 원천의 기준 단위가격 (참고 판정이면 없음)',
  `result` JSON NOT NULL COMMENT '판정 응답 (id와 토큰 제외)',
  `created_at` DATETIME(3) NOT NULL COMMENT '판정 시각',
  PRIMARY KEY (`id`),
  KEY `idx_price_check_account` (`account_id`, `id`),
  KEY `idx_price_check_item` (`item_id`, `created_at`),
  KEY `idx_price_check_conversation` (`conversation_id`),
  KEY `idx_price_check_product` (`product_id`),
  CONSTRAINT `ck_price_check_1` CHECK (via IN ('DIRECT','GANEUMI')),
  CONSTRAINT `ck_price_check_2` CHECK (status IN ('JUDGED','JUDGED_REFERENCE')),
  CONSTRAINT `ck_price_check_3` CHECK (price_label IN ('REGULAR','SALE','MEMBER')),
  CONSTRAINT `ck_price_check_4` CHECK (verdict IN ('CHEAP','NORMAL','EXPENSIVE','REFERENCE')),
  CONSTRAINT `ck_price_check_5` CHECK (size_unit IS NULL OR size_unit IN ('G','KG','ML','L','EA','M')),
  CONSTRAINT `ck_price_check_6` CHECK (primary_source IN ('CHAMGAGYEOK','KAMIS','ONLINE','RECORDS','ITEM_RANGE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '판정';

CREATE TABLE `choice_token` (
  `token_hash` BINARY(32) NOT NULL COMMENT '토큰의 SHA-256',
  `kind` VARCHAR(10) NOT NULL COMMENT '토큰 종류 (CHOICE 되묻기, CONFIRM 구매 확인)',
  `account_id` BIGINT NOT NULL COMMENT '계정 id',
  `conversation_id` BIGINT NULL COMMENT '토큰을 만든 가느미 대화 id',
  `state` JSON NOT NULL COMMENT '이어서 판정할 입력',
  `expires_at` DATETIME(3) NOT NULL COMMENT '만료 시각',
  `used_at` DATETIME(3) NULL COMMENT '사용한 시각',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`token_hash`),
  KEY `idx_choice_token_expires` (`expires_at`),
  KEY `idx_choice_token_account` (`account_id`),
  KEY `idx_choice_token_conversation` (`conversation_id`),
  CONSTRAINT `ck_choice_token_1` CHECK (kind IN ('CHOICE','CONFIRM'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '되묻기와 확인 토큰';

CREATE TABLE `idempotency_key` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '중복 요청 키 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 id',
  `idem_key` VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '앱이 만든 키',
  `endpoint` VARCHAR(40) NOT NULL COMMENT '처음 받은 API (CHECK-01)',
  `created_at` DATETIME(3) NOT NULL COMMENT '받은 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_idempotency_key` (`account_id`, `idem_key`),
  KEY `idx_idempotency_key_created` (`created_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '중복 요청 키';

CREATE TABLE `daily_usage` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '하루 사용량 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 id',
  `usage_date` DATE NOT NULL COMMENT '한국 날짜',
  `kind` VARCHAR(20) NOT NULL COMMENT '사용량 종류',
  `used` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '그날 쓴 횟수',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_daily_usage` (`account_id`, `usage_date`, `kind`),
  CONSTRAINT `ck_daily_usage_1` CHECK (kind IN ('GANEUMI_TURN','PRICE_CHECK'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '하루 사용량';

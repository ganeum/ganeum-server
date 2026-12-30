CREATE TABLE `product_reference` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '상품 기준가 id',
  `product_id` BIGINT NOT NULL COMMENT '상품 id',
  `source` VARCHAR(20) NOT NULL COMMENT '출처',
  `region_code` VARCHAR(10) NOT NULL COMMENT '지역 (NATIONAL, 시도 코드)',
  `as_of` DATE NOT NULL COMMENT '조사일',
  `basis_kind` VARCHAR(15) NOT NULL COMMENT '계산 방법',
  `price` INT UNSIGNED NOT NULL COMMENT '판매가 기준값 (원)',
  `unit_price` DECIMAL(12,2) NULL COMMENT '품목 비교 단위당 기준값 (비교 단위로 바꿀 수 없으면 없음)',
  `min_price` INT UNSIGNED NOT NULL COMMENT '판매가 최저 (원)',
  `max_price` INT UNSIGNED NOT NULL COMMENT '판매가 최고 (원)',
  `sample_kind` VARCHAR(10) NOT NULL COMMENT '표본 종류',
  `sample_count` INT UNSIGNED NOT NULL COMMENT '표본 수',
  `few_samples` BOOLEAN NOT NULL COMMENT '표본 적음',
  `computed_at` DATETIME(3) NOT NULL COMMENT '계산 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_reference` (`product_id`, `source`, `region_code`, `as_of`),
  KEY `idx_product_reference_as_of` (`source`, `as_of`),
  CONSTRAINT `ck_product_reference_1` CHECK (source IN ('CHAMGAGYEOK','ONLINE','KAMIS')),
  CONSTRAINT `ck_product_reference_2` CHECK (basis_kind IN ('MEDIAN','SURVEY_AVG')),
  CONSTRAINT `ck_product_reference_3` CHECK (sample_kind IN ('STORES','POSTS','MARKETS','REGIONS'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '상품 기준가';

CREATE TABLE `item_reference` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '품목 기준가와 범위 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `kind` VARCHAR(10) NOT NULL COMMENT '종류 (PRICE 기준가, RANGE 상품 단위가격 범위)',
  `source` VARCHAR(20) NOT NULL COMMENT '출처',
  `region_code` VARCHAR(10) NOT NULL COMMENT '지역 (NATIONAL, 시도 코드)',
  `as_of` DATE NOT NULL COMMENT '조사일',
  `price` INT UNSIGNED NULL COMMENT 'PRICE: 비교 단위 기준가 (원)',
  `unit_price` DECIMAL(12,2) NULL COMMENT 'PRICE: 비교 단위당 기준값',
  `low_unit_price` DECIMAL(12,2) NULL COMMENT 'RANGE: 단위가격 최저',
  `high_unit_price` DECIMAL(12,2) NULL COMMENT 'RANGE: 단위가격 최고',
  `sample_kind` VARCHAR(10) NOT NULL COMMENT '표본 종류',
  `sample_count` INT UNSIGNED NOT NULL COMMENT '표본 수',
  `computed_at` DATETIME(3) NOT NULL COMMENT '계산 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_reference` (`item_id`, `kind`, `source`, `region_code`, `as_of`),
  KEY `idx_item_reference_as_of` (`source`, `as_of`),
  CONSTRAINT `ck_item_reference_1` CHECK (kind IN ('PRICE','RANGE')),
  CONSTRAINT `ck_item_reference_2` CHECK (source IN ('KAMIS','CHAMGAGYEOK','ONLINE')),
  CONSTRAINT `ck_item_reference_3` CHECK (sample_kind IN ('MARKETS','REGIONS','PRODUCTS')),
  CONSTRAINT `ck_item_reference_4` CHECK (
    (kind = 'PRICE' AND price IS NOT NULL AND unit_price IS NOT NULL)
    OR (kind = 'RANGE' AND low_unit_price IS NOT NULL AND high_unit_price IS NOT NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목 기준가와 범위';

CREATE TABLE `item_trend_point` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '품목 추이 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `source` VARCHAR(10) NOT NULL COMMENT '출처',
  `region_code` VARCHAR(10) NOT NULL COMMENT '지역 (NATIONAL)',
  `point_date` DATE NOT NULL COMMENT '날짜 (KOSIS는 그달 1일)',
  `value` DECIMAL(12,2) NOT NULL COMMENT 'KAMIS는 비교 단위당 가격, KOSIS는 지수',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_trend_point` (`item_id`, `source`, `region_code`, `point_date`),
  KEY `idx_item_trend_point_date` (`source`, `point_date`),
  CONSTRAINT `ck_item_trend_point_1` CHECK (source IN ('KAMIS','KOSIS'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목 추이';

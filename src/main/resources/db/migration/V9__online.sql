-- 같은 번호를 여러 상품이 돌려 쓰는 경우가 있어서 번호와 이름을 합쳐 판매글 하나로 본다.
CREATE TABLE `online_listing` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '온라인 판매글 id',
  `pi` BIGINT NOT NULL COMMENT '출처의 판매글 번호',
  -- 기본 정렬 규칙은 대소문자나 전각 문자만 다른 이름을 같다고 본다.
  `name` VARCHAR(300) COLLATE utf8mb4_0900_bin NOT NULL COMMENT '상품명',
  `parsed_amount` DECIMAL(10,2) NULL COMMENT '이름에서 읽은 한 개 용량',
  `parsed_unit` VARCHAR(4) NULL COMMENT '이름에서 읽은 용량 단위',
  `parsed_pack` SMALLINT UNSIGNED NULL COMMENT '이름에서 읽은 묶음 수',
  `excluded_reason` VARCHAR(20) NULL COMMENT '가격을 상품에 쓰지 않는 이유',
  `first_seen` DATE NOT NULL COMMENT '처음 나온 가격일',
  `last_seen` DATE NOT NULL COMMENT '마지막으로 나온 가격일',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_online_listing` (`pi`, `name`),
  CONSTRAINT `ck_online_listing_1` CHECK (parsed_unit IS NULL OR parsed_unit IN ('G','KG','ML','L','EA','M')),
  CONSTRAINT `ck_online_listing_2` CHECK (excluded_reason IS NULL OR excluded_reason IN ('MIXED_SET','UNPARSED','UNCLEAR_ITEM','REMOVED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '온라인 판매글';

CREATE TABLE `online_listing_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '연결 id',
  `listing_id` BIGINT NOT NULL COMMENT '온라인 판매글 id',
  `item_code` VARCHAR(6) NOT NULL COMMENT '온라인 품목 코드',
  `first_seen` DATE NOT NULL COMMENT '이 품목에서 처음 나온 가격일',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_online_listing_item` (`listing_id`, `item_code`),
  KEY `idx_online_listing_item_code` (`item_code`, `listing_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '온라인 판매글의 온라인 품목';

-- 하루 약 44만 행이라 칼럼과 인덱스를 최소한으로 둔다.
CREATE TABLE `online_price` (
  `listing_id` BIGINT NOT NULL COMMENT '온라인 판매글 id',
  `price_date` DATE NOT NULL COMMENT '가격일',
  `sale_price` INT UNSIGNED NOT NULL COMMENT '할인 전 판매가 (원)',
  `discount_price` INT UNSIGNED NOT NULL COMMENT '할인을 적용한 가격 (원)',
  `source_fetch_id` BIGINT NOT NULL COMMENT '수집 회차 id',
  PRIMARY KEY (`listing_id`, `price_date`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '온라인 가격';

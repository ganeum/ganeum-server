-- 즐겨찾기. Notion 「DB 테이블 설계」 favorite_item, favorite_product 표와 같다.
-- 품목 즐겨찾기는 품목과 크기로, 상품 즐겨찾기는 상품으로 같은지 가려서 테이블을 나눈다.
CREATE TABLE `favorite_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '품목 즐겨찾기 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 (회원, 비회원) id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `size_amount` DECIMAL(10,2) NOT NULL COMMENT '크기',
  `size_unit` VARCHAR(4) NOT NULL COMMENT '크기 단위',
  `quantity` SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '묶음 수',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_favorite_item` (`account_id`, `item_id`, `size_amount`, `size_unit`, `quantity`),
  KEY `idx_favorite_item_item` (`item_id`),
  CONSTRAINT `ck_favorite_item_1` CHECK (size_unit IN ('G','KG','ML','L','EA','M'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목 즐겨찾기';

CREATE TABLE `favorite_product` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '상품 즐겨찾기 id',
  `account_id` BIGINT NOT NULL COMMENT '계정 (회원, 비회원) id',
  `product_id` BIGINT NOT NULL COMMENT '상품 id',
  `quantity` SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '묶음 수',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_favorite_product` (`account_id`, `product_id`, `quantity`),
  KEY `idx_favorite_product_product` (`product_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '상품 즐겨찾기';

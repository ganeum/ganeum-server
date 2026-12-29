CREATE TABLE `kosis_index` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'KOSIS 물가지수 id',
  `source_fetch_id` BIGINT NOT NULL COMMENT '수집 회차 id',
  -- 기준 연도가 바뀌면 같은 품목 코드가 다른 품목을 뜻하기도 한다.
  `table_id` VARCHAR(20) NOT NULL COMMENT 'KOSIS 통계표 id',
  `item_code` VARCHAR(12) NOT NULL COMMENT 'KOSIS 품목 코드',
  `item_name` VARCHAR(50) NOT NULL COMMENT 'KOSIS 품목 이름',
  `region_code` VARCHAR(5) NOT NULL COMMENT '지역 코드 (T10 전국)',
  `month` DATE NOT NULL COMMENT '기준월의 1일',
  `value` DECIMAL(8,3) NOT NULL COMMENT '지수',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_kosis_index` (`table_id`, `item_code`, `region_code`, `month`),
  KEY `idx_kosis_index_source_fetch` (`source_fetch_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'KOSIS 품목별 물가지수';

-- 2025=100 통계표(DT_1M25112)로 바뀌면서 품목 코드가 달라졌다.
UPDATE `item_source_code` SET `code` = 'B01A01109' WHERE `source` = 'KOSIS' AND `code` = 'B01A01110';
UPDATE `item_source_code` SET `code` = 'B09E06101' WHERE `source` = 'KOSIS' AND `code` = 'B08E06101';
UPDATE `item_source_code` SET `code` = 'B09E06103' WHERE `source` = 'KOSIS' AND `code` = 'B08E06104';
UPDATE `item_source_code` SET `code` = 'B09L02204' WHERE `source` = 'KOSIS' AND `code` = 'B08L01204';
UPDATE `item_source_code` SET `code` = 'B09L02208' WHERE `source` = 'KOSIS' AND `code` = 'B08L01208';

-- 새 통계표에는 샴푸가 없다.
UPDATE `item` SET `trend_source` = 'NONE'
WHERE `id` IN (SELECT `item_id` FROM `item_source_code` WHERE `source` = 'KOSIS' AND `code` = 'B07L01206');
DELETE FROM `item_source_code` WHERE `source` = 'KOSIS' AND `code` = 'B07L01206';

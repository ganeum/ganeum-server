ALTER TABLE `item`
  MODIFY COLUMN `trend_source` VARCHAR(20) NOT NULL DEFAULT 'NONE' COMMENT '추이 그래프 출처',
  DROP CHECK `ck_item_3`,
  ADD CONSTRAINT `ck_item_3` CHECK (trend_source IN ('KAMIS','KOSIS','CHAMGAGYEOK','NONE'));

ALTER TABLE `item_trend_point`
  MODIFY COLUMN `source` VARCHAR(20) NOT NULL COMMENT '출처',
  MODIFY COLUMN `point_date` DATE NOT NULL COMMENT '날짜 (KOSIS와 CHAMGAGYEOK은 그달 1일)',
  MODIFY COLUMN `value` DECIMAL(12,2) NOT NULL COMMENT 'KAMIS는 비교 단위당 가격, KOSIS와 CHAMGAGYEOK은 지수',
  DROP CHECK `ck_item_trend_point_1`,
  ADD CONSTRAINT `ck_item_trend_point_1` CHECK (source IN ('KAMIS','KOSIS','CHAMGAGYEOK'));

UPDATE `item` SET `trend_source` = 'CHAMGAGYEOK'
WHERE `trend_source` = 'NONE' AND `judge_source` = 'CHAMGAGYEOK' AND `retired` = FALSE;

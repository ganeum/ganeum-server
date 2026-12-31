CREATE TABLE `item_judge_band` (
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `source` VARCHAR(20) NOT NULL COMMENT '출처',
  `band_pct` DECIMAL(4,1) NOT NULL COMMENT '기준가와 이만큼 벌어지면 싸다, 비싸다로 판정 (%)',
  `sample_count` INT UNSIGNED NOT NULL COMMENT '폭을 구할 때 쓴 가격 수',
  `computed_at` DATETIME(3) NOT NULL COMMENT '계산 시각',
  PRIMARY KEY (`item_id`, `source`),
  CONSTRAINT `ck_item_judge_band_1` CHECK (source IN ('KAMIS','CHAMGAGYEOK','ONLINE')),
  CONSTRAINT `ck_item_judge_band_2` CHECK (band_pct BETWEEN 5 AND 30)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '품목별 판정 폭';

-- 배치는 최근 며칠만 다시 계산하므로, 매장 가격과 3배 넘게 벌어진 온라인 기준가는 여기서 지워야 30일 동안 남지 않는다.
DELETE online
FROM `product_reference` AS online
  JOIN (
    SELECT `product_id`, MAX(`as_of`) AS `as_of`
    FROM `product_reference`
    WHERE `source` = 'CHAMGAGYEOK' AND `region_code` = 'NATIONAL'
    GROUP BY `product_id`) AS latest ON latest.`product_id` = online.`product_id`
  JOIN `product_reference` AS store ON store.`product_id` = latest.`product_id` AND store.`as_of` = latest.`as_of`
   AND store.`source` = 'CHAMGAGYEOK' AND store.`region_code` = 'NATIONAL'
WHERE online.`source` = 'ONLINE' AND (online.`price` > store.`price` * 3 OR online.`price` * 3 < store.`price`);

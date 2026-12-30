UPDATE `item`
SET `compare_amount` = 10, `compare_unit` = 'EA', `compare_label` = '10개', `standard_pack` = '10개'
WHERE `source_name` IN ('사과', '배', '감귤', '키위');

UPDATE `item`
SET `compare_amount` = 5, `compare_unit` = 'EA', `compare_label` = '5개', `standard_pack` = '5개'
WHERE `source_name` = '단감';

UPDATE `item`
SET `compare_amount` = 100, `compare_unit` = 'G', `compare_label` = '100g', `standard_pack` = '100g'
WHERE `source_name` = '바나나';

UPDATE `item`
SET `compare_amount` = 1, `compare_unit` = 'KG', `compare_label` = '1kg', `standard_pack` = '1kg'
WHERE `source_name` = '대파';

-- 육계 10호, 11호, 12호는 단위가 1kg으로 적혀 있지만 값은 100g 가격이라 육계(kg)만 쓴다.
DELETE FROM `item_source_code`
WHERE `source` = 'KAMIS' AND `code` IN ('500-9901-03', '500-9901-04', '500-9901-05');

INSERT INTO `item_source_code` (`item_id`, `source`, `code`, `note`)
SELECT `whole`.`item_id`, `whole`.`source`, `variety`.`code`, `variety`.`note`
FROM `item_source_code` `whole`
  CROSS JOIN (
    SELECT '100-111-10' AS `code`, '10kg' AS `note`
    UNION ALL SELECT '100-111-11', '10kg(햅쌀)'
  ) `variety`
WHERE `whole`.`source` = 'KAMIS' AND `whole`.`code` = '100-111';

DELETE FROM `item_source_code` WHERE `source` = 'KAMIS' AND `code` = '100-111';

-- 버전이 그대로면 앱이 바뀐 비교 단위를 다시 받지 않는다.
INSERT INTO `catalog_version` (`version`, `item_count`, `product_count`, `created_at`)
SELECT UUID(),
       (SELECT COUNT(*) FROM `item` WHERE `retired` = FALSE),
       (SELECT COUNT(*) FROM `product` WHERE `retired` = FALSE),
       UTC_TIMESTAMP(3)
WHERE EXISTS (SELECT 1 FROM `item`);

-- 조기 코드(600-614) 전체에 연결하면 다른 생선인 부세까지 조기 상품이 된다.
-- 품종 이름으로 빼면 KAMIS가 이름을 바꿀 때 다시 들어오므로 품종 코드로 고정한다.
INSERT INTO `item_source_code` (`item_id`, `source`, `code`, `note`)
SELECT `whole`.`item_id`, `whole`.`source`, `variety`.`code`, `variety`.`note`
FROM `item_source_code` `whole`
  CROSS JOIN (
    SELECT '600-614-05' AS `code`, '참조기(국산냉장)' AS `note`
    UNION ALL SELECT '600-614-06', '참조기(국산냉동)'
    UNION ALL SELECT '600-614-07', '굴비(국산)'
  ) `variety`
WHERE `whole`.`source` = 'KAMIS' AND `whole`.`code` = '600-614';

DELETE FROM `item_source_code` WHERE `source` = 'KAMIS' AND `code` = '600-614';

UPDATE `product`
SET `retired` = TRUE
WHERE `id` IN (SELECT `product_id` FROM `product_source_code` WHERE `source` = 'KAMIS' AND `code` = '600-614-08');

DELETE FROM `product_source_code` WHERE `source` = 'KAMIS' AND `code` = '600-614-08';

-- 버전이 그대로면 앱이 품목별 상품 수를 다시 받지 않는다.
INSERT INTO `catalog_version` (`version`, `item_count`, `product_count`, `created_at`)
SELECT UUID(),
       (SELECT COUNT(*) FROM `item` WHERE `retired` = FALSE),
       (SELECT COUNT(*) FROM `product` WHERE `retired` = FALSE),
       UTC_TIMESTAMP(3)
WHERE EXISTS (SELECT 1 FROM `product`);

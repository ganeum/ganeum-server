-- KAMIS가 품종 이름을 바꿔서 같은 코드의 상품이 한 번 더 생겼다. 먼저 있던 상품만 남긴다.
UPDATE `product` `renamed`
  JOIN `product_source_code` `later_link`
    ON `later_link`.`product_id` = `renamed`.`id` AND `later_link`.`source` = 'KAMIS'
  JOIN `product_source_code` `first_link`
    ON `first_link`.`source` = `later_link`.`source`
   AND `first_link`.`code` = `later_link`.`code`
   AND `first_link`.`grade` = `later_link`.`grade`
   AND `first_link`.`product_id` < `later_link`.`product_id`
SET `renamed`.`retired` = TRUE;

DELETE `later_link`
FROM `product_source_code` `later_link`
  JOIN `product_source_code` `first_link`
    ON `first_link`.`source` = `later_link`.`source`
   AND `first_link`.`code` = `later_link`.`code`
   AND `first_link`.`grade` = `later_link`.`grade`
   AND `first_link`.`product_id` < `later_link`.`product_id`
WHERE `later_link`.`source` = 'KAMIS';

-- 버전이 그대로면 앱이 품목별 상품 수를 다시 받지 않는다.
INSERT INTO `catalog_version` (`version`, `item_count`, `product_count`, `created_at`)
SELECT UUID(),
       (SELECT COUNT(*) FROM `item` WHERE `retired` = FALSE),
       (SELECT COUNT(*) FROM `product` WHERE `retired` = FALSE),
       UTC_TIMESTAMP(3)
WHERE EXISTS (SELECT 1 FROM `product`);

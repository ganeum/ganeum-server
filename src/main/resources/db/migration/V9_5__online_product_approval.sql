-- 배치가 저절로 등록한 상품도 관리자가 승인한 뒤에 쓰도록 확인할 묶음으로 되돌린다. 이유는 다음 배치가 다시 정한다.
UPDATE `online_group`
  JOIN `product_source_code` ON `product_source_code`.`source` = 'ONLINE'
   AND `product_source_code`.`code` = CAST(`online_group`.`id` AS CHAR)
  JOIN `product` ON `product`.`id` = `product_source_code`.`product_id` AND `product`.`origin` = 'ONLINE'
SET `online_group`.`status` = 'WAITING', `online_group`.`waiting_reason` = NULL;

DELETE `product_source_code`
FROM `product_source_code`
  JOIN `product` ON `product`.`id` = `product_source_code`.`product_id`
WHERE `product_source_code`.`source` = 'ONLINE' AND `product`.`origin` = 'ONLINE';

UPDATE `product` SET `retired` = TRUE WHERE `origin` = 'ONLINE';

-- 버전이 그대로면 앱이 품목별 상품 수를 다시 받지 않는다.
INSERT INTO `catalog_version` (`version`, `item_count`, `product_count`, `created_at`)
SELECT UUID(),
       (SELECT COUNT(*) FROM `item` WHERE `retired` = FALSE),
       (SELECT COUNT(*) FROM `product` WHERE `retired` = FALSE),
       UTC_TIMESTAMP(3)
WHERE EXISTS (SELECT 1 FROM `product`);

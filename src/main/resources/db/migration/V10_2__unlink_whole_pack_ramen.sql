-- 5개 묶음의 전체 무게(575g)를 한 개 무게로 보고 연결해서 온라인 기준가가 5배로 계산됐다.
DELETE `product_reference`
FROM `product_reference`
  JOIN `product_source_code` ON `product_source_code`.`product_id` = `product_reference`.`product_id`
   AND `product_source_code`.`source` = 'ONLINE'
  JOIN `online_group` ON CAST(`online_group`.`id` AS CHAR) = `product_source_code`.`code`
   AND `online_group`.`clean_name` = '맛있는라면' AND `online_group`.`amount` = 575 AND `online_group`.`unit` = 'G'
  JOIN `online_listing` ON `online_listing`.`group_id` = `online_group`.`id`
WHERE `product_reference`.`source` = 'ONLINE' AND `product_reference`.`as_of` >= `online_listing`.`first_seen`;

DELETE `item_reference`
FROM `item_reference`
  JOIN `online_group` ON `online_group`.`item_id` = `item_reference`.`item_id`
   AND `online_group`.`clean_name` = '맛있는라면' AND `online_group`.`amount` = 575 AND `online_group`.`unit` = 'G'
  JOIN `online_listing` ON `online_listing`.`group_id` = `online_group`.`id`
WHERE `item_reference`.`source` = 'ONLINE' AND `item_reference`.`as_of` >= `online_listing`.`first_seen`;

DELETE `product_source_code`
FROM `product_source_code`
  JOIN `online_group` ON CAST(`online_group`.`id` AS CHAR) = `product_source_code`.`code`
   AND `online_group`.`clean_name` = '맛있는라면' AND `online_group`.`amount` = 575 AND `online_group`.`unit` = 'G'
WHERE `product_source_code`.`source` = 'ONLINE';

UPDATE `online_group`
SET `status` = 'WAITING', `waiting_reason` = NULL
WHERE `clean_name` = '맛있는라면' AND `amount` = 575 AND `unit` = 'G' AND `status` = 'LINKED';

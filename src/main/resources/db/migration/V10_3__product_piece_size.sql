ALTER TABLE `product`
  ADD COLUMN `piece_amount` DECIMAL(10,2) NULL COMMENT '한 개 용량 (출처에 없는 상품만 직접 적음)' AFTER `pack_count`,
  ADD COLUMN `piece_unit` VARCHAR(4) NULL COMMENT '한 개 용량의 단위' AFTER `piece_amount`,
  ADD CONSTRAINT `ck_product_3` CHECK ((piece_amount IS NULL) = (piece_unit IS NULL)),
  ADD CONSTRAINT `ck_product_4` CHECK (piece_unit IS NULL OR piece_unit IN ('G','ML','M'));

UPDATE `product`
SET `piece_unit` = 'G',
    `piece_amount` = CASE `source_key`
      WHEN '참가격:1401' THEN 120
      WHEN '참가격:1406' THEN 115
      WHEN '참가격:237' THEN 120
      WHEN '참가격:553' THEN 120
      WHEN '참가격:1400' THEN 125
      WHEN '참가격:1402' THEN 120
      WHEN '참가격:1682' THEN 115
      WHEN '참가격:1403' THEN 120
      WHEN '참가격:238' THEN 120
      WHEN '참가격:1404' THEN 120
      WHEN '참가격:702' THEN 90
    END
WHERE `source_key` IN (
  '참가격:1401', '참가격:1406', '참가격:237', '참가격:553', '참가격:1400', '참가격:1402',
  '참가격:1682', '참가격:1403', '참가격:238', '참가격:1404', '참가격:702');

-- 배치는 읽은 판매글을 다시 읽지 않으므로, 묶음 전체의 무게를 한 개 무게로 읽은 것은 읽지 않은 상태로 되돌린다.
UPDATE `online_listing`
  JOIN `online_group` ON `online_group`.`id` = `online_listing`.`group_id` AND `online_group`.`status` = 'WAITING'
  JOIN `product` ON `product`.`item_id` = `online_group`.`item_id` AND `product`.`retired` = FALSE
   AND `product`.`pack_count` > 1
   AND `online_group`.`clean_name` LIKE CONCAT('%', `product`.`clean_name`)
   AND `online_group`.`unit` = COALESCE(`product`.`piece_unit`, `product`.`amount_unit`)
   AND `online_group`.`amount` = COALESCE(`product`.`piece_amount` * `product`.`pack_count`, `product`.`amount`)
SET `online_listing`.`group_id` = NULL,
    `online_listing`.`parsed_amount` = NULL,
    `online_listing`.`parsed_unit` = NULL,
    `online_listing`.`parsed_pack` = NULL
WHERE `online_listing`.`excluded_reason` IS NULL AND COALESCE(`online_group`.`waiting_reason`, '') <> 'REOPENED';

DELETE `online_group`
FROM `online_group`
  LEFT JOIN `online_listing` ON `online_listing`.`group_id` = `online_group`.`id`
WHERE `online_group`.`status` = 'WAITING' AND `online_listing`.`id` IS NULL;

-- 이유가 비어 있어야 다음 배치가 새 규칙으로 다시 확인한다.
UPDATE `online_group`
  JOIN `product` ON `product`.`item_id` = `online_group`.`item_id` AND `product`.`retired` = FALSE
   AND `online_group`.`clean_name` LIKE CONCAT('%', `product`.`clean_name`)
SET `online_group`.`waiting_reason` = NULL
WHERE `online_group`.`status` = 'WAITING' AND `online_group`.`waiting_reason` <> 'REOPENED';

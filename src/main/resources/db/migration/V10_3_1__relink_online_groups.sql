-- 배치는 읽은 판매글을 다시 읽지 않으므로, 이미 있는 상품과 용량이 같은 판매글은 읽지 않은 상태로 되돌려 새 규칙으로 읽게 한다.
UPDATE `online_listing`
  JOIN `online_group` ON `online_group`.`id` = `online_listing`.`group_id` AND `online_group`.`status` = 'WAITING'
  JOIN `product` ON `product`.`item_id` = `online_group`.`item_id` AND `product`.`retired` = FALSE
   AND `online_group`.`unit` = COALESCE(`product`.`piece_unit`, `product`.`amount_unit`)
   AND `online_group`.`amount` IN (
     ROUND(COALESCE(`product`.`piece_amount`, `product`.`amount` / `product`.`pack_count`), 2),
     COALESCE(`product`.`piece_amount` * `product`.`pack_count`, `product`.`amount`))
SET `online_listing`.`group_id` = NULL,
    `online_listing`.`parsed_amount` = NULL,
    `online_listing`.`parsed_unit` = NULL,
    `online_listing`.`parsed_pack` = NULL
WHERE `online_listing`.`excluded_reason` IS NULL AND COALESCE(`online_group`.`waiting_reason`, '') <> 'REOPENED';

DELETE `online_group`
FROM `online_group`
  LEFT JOIN `online_listing` ON `online_listing`.`group_id` = `online_group`.`id`
WHERE `online_group`.`status` = 'WAITING' AND `online_listing`.`id` IS NULL;

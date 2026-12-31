-- 받은 건수보다 저장된 행이 적으면 같은 행을 두 번 받고 다른 행을 놓친 수집이다.
UPDATE `source_fetch`
SET `status` = 'FAILED',
    `error` = '같은 행을 두 번 받아서 빠진 행이 있어요'
WHERE `source` = 'KAMIS_RETAIL'
  AND `status` = 'SUCCEEDED'
  AND `row_count` + `skipped_count` > (
    SELECT COUNT(*)
    FROM `kamis_price`
    WHERE `survey_date` BETWEEN `source_fetch`.`params` ->> '$.from' AND `source_fetch`.`params` ->> '$.to');

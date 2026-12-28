-- 관리자가 카탈로그를 바꾼 기록. 추가만 하고 고치지 않는다.
-- 바꾸기 전과 후의 행 전체를 JSON으로 남겨서, 나중에 어느 시점의 값으로든 되돌릴 수 있게 한다.
CREATE TABLE `catalog_change` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '변경 기록 id',
  `account_id` BIGINT NOT NULL COMMENT '바꾼 관리자의 계정 id',
  `version` VARCHAR(40) NOT NULL COMMENT '이 변경으로 만든 카탈로그 버전',
  `target_type` VARCHAR(20) NOT NULL COMMENT '바꾼 대상의 종류',
  `target_id` BIGINT NOT NULL COMMENT '바꾼 행의 id',
  `action` VARCHAR(10) NOT NULL COMMENT '한 일',
  `before_value` JSON NULL COMMENT '바꾸기 전 값 (추가면 없음)',
  `after_value` JSON NULL COMMENT '바꾼 뒤 값 (삭제면 없음)',
  `created_at` DATETIME(3) NOT NULL COMMENT '바꾼 시각',
  PRIMARY KEY (`id`),
  KEY `idx_catalog_change_target` (`target_type`, `target_id`),
  CONSTRAINT `ck_catalog_change_1` CHECK (target_type IN ('CATEGORY','ITEM','ITEM_ALIAS','ITEM_SOURCE_CODE')),
  CONSTRAINT `ck_catalog_change_2` CHECK (action IN ('CREATE','UPDATE','DELETE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '카탈로그 변경 기록';

CREATE TABLE `online_group` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '온라인 묶음 id',
  `item_id` BIGINT NOT NULL COMMENT '품목 id',
  `clean_name` VARCHAR(100) COLLATE utf8mb4_0900_bin NOT NULL COMMENT '비교용 이름 (공백, 기호, 규격 제거)',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '한 개 용량',
  `unit` VARCHAR(4) NOT NULL COMMENT '용량 단위',
  `name` VARCHAR(100) NOT NULL COMMENT '상품으로 등록할 때 쓰는 이름',
  `listing_count` INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '묶음에 넣은 판매글 수',
  `status` VARCHAR(10) NOT NULL COMMENT '상태',
  `waiting_reason` VARCHAR(20) NULL COMMENT '저절로 등록하지 않은 이유 (아직 판단하지 않았으면 없음)',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_online_group` (`item_id`, `clean_name`, `amount`, `unit`),
  KEY `idx_online_group_reason` (`status`, `waiting_reason`),
  KEY `idx_online_group_count` (`status`, `listing_count`),
  CONSTRAINT `ck_online_group_1` CHECK (status IN ('WAITING','LINKED','SKIPPED')),
  CONSTRAINT `ck_online_group_2` CHECK (unit IN ('G','ML','EA','M'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '온라인 판매글 묶음';

ALTER TABLE `online_listing`
  ADD COLUMN `group_id` BIGINT NULL COMMENT '온라인 묶음 id (이름을 읽지 못했거나 가늠 품목이 아니면 없음)' AFTER `parsed_pack`,
  ADD KEY `idx_online_listing_group` (`group_id`, `excluded_reason`);

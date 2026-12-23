CREATE TABLE `refresh_token` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'refresh 토큰 id',
  `account_id` BIGINT NOT NULL COMMENT '회원 id',
  `token_hash` BINARY(32) NOT NULL COMMENT '토큰의 SHA-256',
  `family_id` BINARY(16) NOT NULL COMMENT '한 번의 로그인에서 이어진 토큰 묶음',
  `expires_at` DATETIME(3) NOT NULL COMMENT '만료 시각',
  `used_at` DATETIME(3) NULL COMMENT '새 토큰으로 바꾼 시각',
  `revoked_at` DATETIME(3) NULL COMMENT '로그아웃이나 탈취 감지로 폐기한 시각',
  `created_at` DATETIME(3) NOT NULL COMMENT '만든 시각',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refresh_token_hash` (`token_hash`),
  KEY `idx_refresh_token_family` (`family_id`),
  KEY `idx_refresh_token_expires` (`expires_at`),
  KEY `idx_refresh_token_account` (`account_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'refresh 토큰';

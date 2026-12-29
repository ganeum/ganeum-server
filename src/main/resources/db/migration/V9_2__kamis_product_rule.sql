-- 품목 기준가로 판정하는 품목은 상품이 없어서 비워 둔다.
ALTER TABLE `item`
  ADD COLUMN `kamis_product_rule` VARCHAR(20) NULL COMMENT 'KAMIS 상품을 나누는 기준 (없으면 상품을 만들지 않음)' AFTER `trend_source`,
  ADD CONSTRAINT `ck_item_4` CHECK (kamis_product_rule IS NULL OR kamis_product_rule IN ('VARIETY','GRADE','VARIETY_GRADE'));

UPDATE `item` SET `kamis_product_rule` = 'VARIETY_GRADE'
WHERE `source_name` IN ('계란', '한우', '수입 소고기', '오징어', '고등어', '갈치', '조기', '명태');
UPDATE `item` SET `kamis_product_rule` = 'VARIETY' WHERE `source_name` IN ('돼지고기', '홍합', '김', '꽃게');
UPDATE `item` SET `kamis_product_rule` = 'GRADE' WHERE `source_name` = '마른멸치';

-- 등급 없음을 「-」와 빈 문자열로 섞어 적으면 같은 연결이 두 번 생긴다.
UPDATE `product_source_code` SET `grade` = '' WHERE `source` = 'KAMIS' AND `grade` = '-';

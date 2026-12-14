-- 즐겨찾기를 북마크로 이름만 바꾼다.
RENAME TABLE `favorite_item` TO `bookmark_item`, `favorite_product` TO `bookmark_product`;

ALTER TABLE `bookmark_item`
  MODIFY `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '품목 북마크 id',
  RENAME INDEX `uk_favorite_item` TO `uk_bookmark_item`,
  RENAME INDEX `idx_favorite_item_item` TO `idx_bookmark_item_item`,
  DROP CHECK `ck_favorite_item_1`,
  ADD CONSTRAINT `ck_bookmark_item_1` CHECK (size_unit IN ('G','KG','ML','L','EA','M')),
  COMMENT = '품목 북마크';

ALTER TABLE `bookmark_product`
  MODIFY `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '상품 북마크 id',
  RENAME INDEX `uk_favorite_product` TO `uk_bookmark_product`,
  RENAME INDEX `idx_favorite_product_product` TO `idx_bookmark_product_product`,
  COMMENT = '상품 북마크';

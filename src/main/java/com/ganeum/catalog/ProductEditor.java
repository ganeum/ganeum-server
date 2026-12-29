package com.ganeum.catalog;

import java.util.Set;

public interface ProductEditor {

    long saveOnlineProduct(String sourceKey, ProductDetails details);

    /** 다른 묶음도 이 상품에 연결했을 수 있어서 {@link #unlink} 뒤에 부른다. */
    void retireUnlinkedOnlineProduct(String sourceKey);

    SavedProduct saveCatalogProduct(String sourceKey, ProductDetails details);

    /** 한꺼번에 너무 많이 사라지면 출처가 목록을 덜 보낸 것으로 보고 중지하지 않는다. */
    void retireUnlistedProducts(String sourceKeyPrefix, Set<String> listedSourceKeys);

    void link(long productId, ProductSource source, String code, String grade);

    void unlink(ProductSource source, String code);

    record SavedProduct(long id, boolean changed) {}
}

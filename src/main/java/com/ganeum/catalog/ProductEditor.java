package com.ganeum.catalog;

import java.util.Set;

public interface ProductEditor {

    long addOnlineProduct(String sourceKey, ProductDetails details);

    SavedProduct saveCatalogProduct(String sourceKey, ProductDetails details);

    /** 한꺼번에 너무 많이 사라지면 출처가 목록을 덜 보낸 것으로 보고 중지하지 않는다. */
    void retireUnlistedProducts(String sourceKeyPrefix, Set<String> listedSourceKeys);

    void link(long productId, ProductSource source, String code, String grade);

    record SavedProduct(long id, boolean changed) {}
}

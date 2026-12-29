package com.ganeum.catalog;

public interface ProductEditor {

    long addOnlineProduct(String sourceKey, ProductDetails details);

    void link(long productId, ProductSource source, String code, String grade);
}

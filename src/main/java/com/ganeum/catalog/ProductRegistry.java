package com.ganeum.catalog;

import java.util.function.Consumer;

public interface ProductRegistry {

    /** 트랜잭션을 시작한 메서드에서 부르면 잠그기 전에 읽은 옛 값으로 상품을 만들게 된다. */
    void change(Consumer<ProductEditor> changes);
}

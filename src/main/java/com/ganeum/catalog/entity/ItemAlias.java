package com.ganeum.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "item_alias")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long itemId;

    private String alias;

    public static ItemAlias create(long itemId, String alias) {
        ItemAlias itemAlias = new ItemAlias();
        itemAlias.itemId = itemId;
        itemAlias.alias = alias;
        return itemAlias;
    }
}

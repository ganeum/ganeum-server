package com.ganeum.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "item_source_code")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ItemSourceCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long itemId;

    @Enumerated(EnumType.STRING)
    private ItemSource source;

    private String code;

    private String note;

    private String excludedVarieties;

    public static ItemSourceCode create(
            long itemId, ItemSource source, String code, String note, String excludedVarieties) {
        ItemSourceCode sourceCode = new ItemSourceCode();
        sourceCode.itemId = itemId;
        sourceCode.source = source;
        sourceCode.code = code;
        sourceCode.changeNote(note);
        sourceCode.changeExcludedVarieties(excludedVarieties);
        return sourceCode;
    }

    public void changeCode(String code) {
        this.code = code;
    }

    public void changeNote(String note) {
        this.note = emptyToNull(note);
    }

    public void changeExcludedVarieties(String excludedVarieties) {
        this.excludedVarieties = emptyToNull(excludedVarieties);
    }

    private static String emptyToNull(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        return value;
    }
}

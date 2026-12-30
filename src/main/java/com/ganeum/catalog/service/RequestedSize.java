package com.ganeum.catalog.service;

import com.ganeum.catalog.Quantity;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record RequestedSize(BigDecimal amount, String unit) {

    // 범위는 bookmark_item의 DECIMAL(10,2), CHECK와 같아야 한다.
    private static final Pattern FORMAT = Pattern.compile("(\\d{1,8}(?:\\.\\d{1,2})?)(G|KG|ML|L|EA|M)");

    static RequestedSize parse(String size) {
        Matcher matcher = FORMAT.matcher(size);
        if (!matcher.matches()) {
            throw invalid();
        }
        BigDecimal amount = new BigDecimal(matcher.group(1));
        if (amount.signum() == 0) {
            throw invalid();
        }
        return new RequestedSize(amount, matcher.group(2));
    }

    Quantity toQuantity() {
        return Quantity.of(amount, unit);
    }

    private static ApiException invalid() {
        return new ApiException(ErrorCode.VALIDATION, "규격은 30EA처럼 숫자와 단위로 적어 주세요.");
    }
}

package com.ganeum.source.repository.query;

import static org.jooq.impl.DSL.noCondition;

import com.ganeum.source.reference.ReferenceScope;
import org.jooq.Condition;
import org.jooq.Field;

final class ScopeConditions {

    private ScopeConditions() {}

    static Condition includes(ReferenceScope scope, Field<Long> itemId) {
        if (scope.isEveryItem()) {
            return noCondition();
        }
        return itemId.in(scope.itemIds());
    }
}

package com.ganeum.catalog.search;

import java.util.List;

public record SearchableItem(long id, long categoryId, String name, String iconKey, List<String> aliases) {}

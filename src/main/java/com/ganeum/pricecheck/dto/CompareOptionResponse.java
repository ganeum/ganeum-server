package com.ganeum.pricecheck.dto;

import java.util.List;

public record CompareOptionResponse(
        List<Option> regions, List<Option> channels, List<Option> periods, Defaults defaults) {

    public record Option(String code, String name) {}

    public record Defaults(String region, String channel, String period) {}
}

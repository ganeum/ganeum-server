package com.ganeum.source.controller;

import com.ganeum.source.dto.ItemTrendResponse;
import com.ganeum.source.service.ItemTrendService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/items/{itemId}/trend")
@RequiredArgsConstructor
public class ItemTrendController {

    private final ItemTrendService itemTrendService;

    @GetMapping
    public ItemTrendResponse getTrend(@PathVariable long itemId, @RequestParam(defaultValue = "3M") String period) {
        return itemTrendService.getTrend(itemId, period);
    }
}

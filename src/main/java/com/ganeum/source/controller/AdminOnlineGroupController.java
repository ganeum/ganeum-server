package com.ganeum.source.controller;

import com.ganeum.source.dto.LinkedOnlineGroupListResponse;
import com.ganeum.source.dto.LinkedOnlineGroupResponse;
import com.ganeum.source.dto.OnlineGroupApproveRequest;
import com.ganeum.source.dto.OnlineGroupLinkRequest;
import com.ganeum.source.dto.OnlineGroupListResponse;
import com.ganeum.source.dto.OnlineGroupResponse;
import com.ganeum.source.service.online.OnlineGroupAdminService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/online-groups")
@RequiredArgsConstructor
public class AdminOnlineGroupController {

    private final OnlineGroupAdminService onlineGroupAdminService;

    @GetMapping
    public OnlineGroupListResponse getGroups(
            @RequestParam(required = false) Boolean approvable,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return onlineGroupAdminService.getGroups(approvable, cursor, limit);
    }

    @GetMapping("/{groupId}")
    public OnlineGroupResponse getGroup(@PathVariable long groupId) {
        return onlineGroupAdminService.getGroup(groupId);
    }

    @GetMapping("/linked")
    public LinkedOnlineGroupListResponse getLinkedGroups(
            @RequestParam(name = "q", defaultValue = "") @Size(max = 50) String query,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return onlineGroupAdminService.getLinkedGroups(query, cursor, limit);
    }

    @GetMapping("/linked/{groupId}")
    public LinkedOnlineGroupResponse getLinkedGroup(@PathVariable long groupId) {
        return onlineGroupAdminService.getLinkedGroup(groupId);
    }

    @PostMapping("/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@Valid @RequestBody OnlineGroupApproveRequest request) {
        onlineGroupAdminService.approve(request);
    }

    @PostMapping("/{groupId}/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void link(@PathVariable long groupId, @Valid @RequestBody OnlineGroupLinkRequest request) {
        onlineGroupAdminService.link(groupId, request);
    }

    @PostMapping("/{groupId}/skip")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void skip(@PathVariable long groupId) {
        onlineGroupAdminService.skip(groupId);
    }

    @PostMapping("/{groupId}/reopen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reopen(@PathVariable long groupId) {
        onlineGroupAdminService.reopen(groupId);
    }
}

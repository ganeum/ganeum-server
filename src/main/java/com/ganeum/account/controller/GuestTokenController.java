package com.ganeum.account.controller;

import com.ganeum.account.dto.GuestTokenRequest;
import com.ganeum.account.dto.GuestTokenResponse;
import com.ganeum.account.service.GuestTokenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class GuestTokenController {

    private final GuestTokenService guestTokenService;

    @PostMapping("/guest")
    @ResponseStatus(HttpStatus.CREATED)
    public GuestTokenResponse issueGuestToken(@Valid @RequestBody GuestTokenRequest request) {
        return guestTokenService.issueGuestToken(request.deviceId());
    }
}

package com.ganeum.source.controller;

import com.ganeum.source.dto.SourceFetchStartResponse;
import com.ganeum.source.service.chamgagyeok.ChamgagyeokCsvService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.io.InputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/chamgagyeok-csv")
@RequiredArgsConstructor
public class AdminChamgagyeokCsvController {

    private final ChamgagyeokCsvService chamgagyeokCsvService;

    @PostMapping(consumes = "text/csv")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SourceFetchStartResponse load(@RequestParam @NotBlank @Size(max = 200) String fileName, InputStream content)
            throws IOException {
        return new SourceFetchStartResponse(chamgagyeokCsvService.load(fileName, content));
    }
}

package com.ganeum.pricecheck.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Objects;

public record ChoiceRequest(
        @NotBlank @Size(max = 100) String choiceToken,
        @Pattern(regexp = "\\d{1,18}") String optionId,
        Boolean notListed,
        @Size(max = 60) String productName) {

    public ChoiceRequest {
        notListed = Objects.requireNonNullElse(notListed, false);
    }
}

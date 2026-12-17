package io.github.lakshdarji.approvals.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record NewRequest(
        @NotNull RequestType type,
        @NotBlank @Size(max = 120) String title,
        @Size(max = 1000) String details,
        LocalDate startDate,
        LocalDate endDate,
        @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount) {}

package com.haedong.erp.domains.leave.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ForbiddenCreateRequest(
        @NotNull LocalDate workDate,
        @Size(max = 100) String memo
) {
}

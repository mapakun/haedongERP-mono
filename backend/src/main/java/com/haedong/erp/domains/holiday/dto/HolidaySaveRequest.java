package com.haedong.erp.domains.holiday.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record HolidaySaveRequest(
        @NotNull LocalDate holidayDate,
        @NotBlank @Size(max = 50) String name
) {
}

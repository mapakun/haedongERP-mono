package com.haedong.erp.domains.leave.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** 그달 차수 일정 통째 저장 (빠진 차수는 삭제). 시각은 한국 시간 */
public record RoundSaveRequest(@NotNull @Size(max = 3) List<@NotNull @Valid Item> rounds) {

    public record Item(
            @NotNull @Min(1) @Max(3) Integer roundNo,
            @NotNull LocalDateTime openAt,
            @NotNull LocalDateTime closeAt
    ) {
    }
}

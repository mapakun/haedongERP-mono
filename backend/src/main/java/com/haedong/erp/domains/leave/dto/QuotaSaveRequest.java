package com.haedong.erp.domains.leave.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** 날짜별 TO 저장. 보낸 날짜만 바뀐다. quota 가 null 이면 그날 TO 를 지운다(미입력) */
public record QuotaSaveRequest(@NotNull @Size(max = 31) List<@NotNull @Valid Item> items) {

    public record Item(
            @NotNull LocalDate workDate,
            @Min(0) @Max(999) Integer quota
    ) {
    }
}

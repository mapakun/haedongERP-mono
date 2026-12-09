package com.haedong.erp.domains.leave.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 그달 Block 통째 저장 (한 기사를 한 달 전체 막으려면 1·2·3차를 모두 넣는다) */
public record BlockSaveRequest(@NotNull @Size(max = 1000) List<@NotNull @Valid Item> items) {

    public record Item(
            @NotNull @Min(1) @Max(3) Integer roundNo,
            @NotBlank @Size(max = 50) String employeeName,
            @Size(max = 100) String memo
    ) {
    }
}

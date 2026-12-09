package com.haedong.erp.domains.leave.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** 사전휴무 입력: 한 기사의 그달 여러 날짜 */
public record PreLeaveCreateRequest(
        @NotBlank @Size(max = 50) String employeeName,
        @NotEmpty @Size(max = 31) List<@NotNull LocalDate> dates,
        @Size(max = 200) String memo
) {
}

package com.haedong.erp.domains.leave.dto;

import com.haedong.erp.domains.leave.LeaveType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** 기사 신청: 날짜와 종류 (종류가 차수를 정한다. 사전휴무 PRE 는 기사가 넣을 수 없음) */
public record LeaveApplyRequest(
        @NotNull LocalDate workDate,
        @NotNull LeaveType leaveType
) {
}

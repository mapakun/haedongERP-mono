package com.haedong.erp.domains.leave.dto;

import com.haedong.erp.domains.leave.LeaveBlock;

import java.util.List;

/** 휴무신청 관리 화면 (한 달) */
public record LeaveAdminResponse(
        int year,
        int month,
        int lastDay,
        List<LeaveRoundView> rounds,
        List<LeaveDayView> days,
        List<LeaveBlock> blocks,
        List<LeaveRequestView> requests
) {
}

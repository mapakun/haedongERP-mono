package com.haedong.erp.domains.leave.dto;

import com.haedong.erp.domains.leave.RoundState;

import java.time.LocalDateTime;

/** 차수 일정 한 줄 (시각은 한국 시간) */
public record LeaveRoundView(
        int roundNo,
        LocalDateTime openAt,
        LocalDateTime closeAt,
        LocalDateTime confirmedAt,
        String confirmedByName,
        RoundState state
) {
}

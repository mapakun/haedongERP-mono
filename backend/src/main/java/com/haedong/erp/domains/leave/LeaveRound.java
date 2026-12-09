package com.haedong.erp.domains.leave;

import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

/** 한 달의 한 차수 신청 일정 (hd_leave_round) */
@Getter
@NoArgsConstructor
public class LeaveRound {

    private int roundNo;
    private OffsetDateTime openAt;
    private OffsetDateTime closeAt;
    private OffsetDateTime confirmedAt;
    private String confirmedByName;

    /** 테스트용 */
    LeaveRound(int roundNo, OffsetDateTime openAt, OffsetDateTime closeAt, OffsetDateTime confirmedAt) {
        this.roundNo = roundNo;
        this.openAt = openAt;
        this.closeAt = closeAt;
        this.confirmedAt = confirmedAt;
    }
}

package com.haedong.erp.domains.duty;

import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 근무표 칸에 덧씌워 보여줄 휴무 (휴무신청의 살아 있는 신청: 신청 APPLIED / 확정 WON).
 * 근무표 데이터(override)는 건드리지 않고 표시만 한다 — 반려·탈락되면 자동으로 사라진다.
 */
@Getter
@NoArgsConstructor
public class DutyLeaveMark {

    private String employeeName;
    private LocalDate workDate;
    /** PRE, SELECT, COMFORT, ANNUAL, ABSENCE */
    private String leaveType;
    /** APPLIED, WON */
    private String status;
}

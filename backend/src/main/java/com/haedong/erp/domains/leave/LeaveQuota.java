package com.haedong.erp.domains.leave;

import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** 날짜별 휴무 TO (hd_leave_quota) */
@Getter
@NoArgsConstructor
public class LeaveQuota {

    private LocalDate workDate;
    private int quota;
}

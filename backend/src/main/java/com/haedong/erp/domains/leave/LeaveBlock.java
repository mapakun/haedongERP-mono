package com.haedong.erp.domains.leave;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 그달 한 차수에 신청을 막은 기사 (hd_leave_block) */
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class LeaveBlock {

    private int roundNo;
    private String employeeName;
    private String memo;
}

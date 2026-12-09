package com.haedong.erp.domains.leave;

/**
 * 휴무 종류와 신청 차수. 차수가 종류를 정한다.
 * 0차 사전휴무(관리자 입력), 1차 선택휴무, 2차 위로휴무, 3차 연차·결근
 */
public enum LeaveType {
    PRE(0), SELECT(1), COMFORT(2), ANNUAL(3), ABSENCE(3);

    private final int roundNo;

    LeaveType(int roundNo) {
        this.roundNo = roundNo;
    }

    public int roundNo() {
        return roundNo;
    }
}

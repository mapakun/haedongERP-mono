package com.haedong.erp.domains.leave;

/**
 * 신청 상태. 신청(APPLIED)과 확정(WON)만 "살아 있는" 신청이라 근무표에 표시되고 TO 를 차지한다.
 * 취소·반려·탈락은 지우지 않고 이력으로 남긴다.
 */
public enum LeaveStatus {
    /** 신청함 (차수 확정 전) */
    APPLIED,
    /** 확정 (서열·TO 안에 들었거나 TO 와 상관없는 신청, 사전휴무) */
    WON,
    /** 탈락 (차수 확정 때 서열에서 밀림) */
    LOST,
    /** 관리자 반려 */
    REJECTED,
    /** 기사 본인 취소 */
    CANCELED;

    public boolean isActive() {
        return this == APPLIED || this == WON;
    }
}

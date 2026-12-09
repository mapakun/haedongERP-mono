package com.haedong.erp.domains.leave;

/** 신청 차수의 지금 상태 */
public enum RoundState {
    /** 오픈 전 */
    BEFORE_OPEN,
    /** 신청 기간이지만 앞 차수가 아직 확정되지 않아 신청을 받을 수 없음 */
    WAITING_PREVIOUS,
    /** 신청 받는 중 */
    OPEN,
    /** 마감, 관리자 확정 대기 */
    CLOSED,
    /** 확정 완료 */
    CONFIRMED
}

package com.haedong.erp.domains.leave.dto;

/** 차수 확정 결과: 확정 건수, 탈락 건수 */
public record ConfirmResult(int won, int lost) {
}

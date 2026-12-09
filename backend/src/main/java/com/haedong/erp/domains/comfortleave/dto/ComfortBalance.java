package com.haedong.erp.domains.comfortleave.dto;

import java.time.LocalDate;

/**
 * 한 기사의 어느 날짜 기준 위로휴가 잔여 (휴무신청에서 사용).
 *
 * @param remaining 위로휴가 메뉴의 잔여 (발생 - 기록된 사용)
 * @param from      잔여를 세는 기간 시작 (정규직: 그해 1월 1일, 촉탁직: 계약 시작일)
 * @param to        잔여를 세는 기간 끝 (정규직: 그해 12월 31일, 촉탁직: 계약 만료일)
 */
public record ComfortBalance(int remaining, LocalDate from, LocalDate to) {
}

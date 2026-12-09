package com.haedong.erp.domains.leave.dto;

import java.time.LocalDate;

/**
 * 관리 화면의 날짜 한 칸.
 *
 * @param holidayName   공휴일 이름 (아니면 null)
 * @param forbidden     추가 금지일인지
 * @param forbiddenMemo 추가 금지일 메모
 * @param quota         TO (미입력이면 null)
 */
public record LeaveDayView(
        LocalDate date,
        String holidayName,
        boolean forbidden,
        String forbiddenMemo,
        Integer quota
) {
}

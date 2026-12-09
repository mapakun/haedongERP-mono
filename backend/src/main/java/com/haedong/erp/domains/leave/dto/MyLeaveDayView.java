package com.haedong.erp.domains.leave.dto;

import com.haedong.erp.domains.duty.Shift;

import java.time.LocalDate;

/**
 * 기사 신청 화면의 날짜 한 칸. 자리·신청자·순위는 지금 열린 차수 기준 (열린 차수가 없으면 null).
 *
 * @param shift       원래 근무 (근무표 미설정이면 null)
 * @param holidayName 공휴일 이름 (아니면 null)
 * @param forbidden   추가 금지일인지
 * @param quota       TO (미입력이면 null)
 * @param slots       이번 차수에 나눌 자리 = TO − 앞 차수 확정 인원
 * @param applicants  이번 차수 TO 차지 신청자 수
 * @param myRank      내가 신청했거나 신청한다면 서열 순위 (1부터)
 * @param canEnter    지금 신청하면 서열상 자리 안에 드는지
 */
public record MyLeaveDayView(
        LocalDate date,
        Shift shift,
        String holidayName,
        boolean forbidden,
        Integer quota,
        Integer slots,
        Integer applicants,
        Integer myRank,
        Boolean canEnter
) {
}

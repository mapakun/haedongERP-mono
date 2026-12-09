package com.haedong.erp.domains.leave.dto;

import java.util.List;

/**
 * 기사 본인의 휴무 신청 화면 (한 달).
 *
 * @param seniorityNo      내 서열 (전속기사가 아니면 null → 신청 불가)
 * @param openRound        지금 신청 받는 차수 (없으면 null)
 * @param blockedRounds    내가 막힌 차수
 * @param comfortAvailable 지금 더 넣을 수 있는 위로 개수 (위로휴가 대상자가 아니면 null)
 * @param selectCount      이번 달 살아 있는 선택휴무 개수
 */
public record MyLeaveResponse(
        int year,
        int month,
        int lastDay,
        String employeeName,
        Integer seniorityNo,
        Integer openRound,
        List<LeaveRoundView> rounds,
        List<Integer> blockedRounds,
        Integer comfortAvailable,
        int selectCount,
        List<MyLeaveDayView> days,
        List<LeaveRequestView> requests
) {
}

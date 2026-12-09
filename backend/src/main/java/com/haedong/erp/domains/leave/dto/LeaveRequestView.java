package com.haedong.erp.domains.leave.dto;

import com.haedong.erp.domains.duty.Shift;
import com.haedong.erp.domains.leave.LeaveStatus;
import com.haedong.erp.domains.leave.LeaveType;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 신청 한 건.
 *
 * @param seniorityNo     지금 서열 (없으면 null)
 * @param consumesQuota   TO 를 차지하는 신청인지
 * @param projectedWin    신청(APPLIED) 상태일 때, 지금 확정한다면 들어가는지. 그 밖의 상태는 null
 * @param comfortRecorded 위로휴가 메뉴에 같은 날짜 사용 기록이 있는지 (2차 위로에서만 의미)
 */
public record LeaveRequestView(
        Long id,
        String employeeName,
        Integer seniorityNo,
        LocalDate workDate,
        int roundNo,
        LeaveType leaveType,
        Shift baseShift,
        LeaveStatus status,
        String memo,
        boolean consumesQuota,
        Boolean projectedWin,
        boolean comfortRecorded,
        LocalDateTime createdAt,
        LocalDateTime decidedAt,
        String decidedByName
) {
}

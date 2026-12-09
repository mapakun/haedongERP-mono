package com.haedong.erp.domains.leave;

import com.haedong.erp.domains.duty.Shift;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 휴무 신청 한 건 (hd_leave_request) */
@Getter
@NoArgsConstructor
public class LeaveRequest {

    private Long id;
    private String employeeName;
    private LocalDate workDate;
    private int roundNo;
    private LeaveType leaveType;
    /** 신청할 때 그날의 원래 근무 */
    private Shift baseShift;
    private LeaveStatus status;
    private String memo;
    private OffsetDateTime createdAt;
    private OffsetDateTime decidedAt;
    private String decidedByName;
    /** 위로휴가 메뉴에 같은 날짜 사용 기록이 있는지 (2차 위로 신청에서만 의미 있음) */
    private boolean comfortRecorded;

    /** 테스트용 */
    LeaveRequest(Long id, String employeeName, LocalDate workDate, LeaveType leaveType, Shift baseShift,
                 LeaveStatus status) {
        this.id = id;
        this.employeeName = employeeName;
        this.workDate = workDate;
        this.roundNo = leaveType.roundNo();
        this.leaveType = leaveType;
        this.baseShift = baseShift;
        this.status = status;
    }

    /**
     * TO 를 차지하는 신청인지. 사전휴무는 TO 를 따로 빼고 입력하므로 차지하지 않고,
     * 원래 "휴"인 날에 넣은 위로·연차(유급 처리용)는 근무 인원이 줄지 않으므로 차지하지 않는다.
     */
    public boolean consumesQuota() {
        return leaveType != LeaveType.PRE && baseShift != Shift.OFF;
    }
}

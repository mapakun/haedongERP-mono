package com.haedong.erp.domains.leave;

import com.haedong.erp.domains.duty.DutyService;
import com.haedong.erp.domains.duty.dto.DutyDriverResponse;
import com.haedong.erp.domains.leave.dto.LeaveRequestView;
import com.haedong.erp.domains.leave.dto.LeaveRoundView;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 관리 화면·기사 화면이 같이 쓰는 조회 도우미 */
final class LeaveViews {

    private LeaveViews() {
    }

    /** 전속기사 이름 → 서열 번호 */
    static Map<String, Integer> seniorityMap(DutyService dutyService) {
        Map<String, Integer> map = new HashMap<>();
        for (DutyDriverResponse driver : dutyService.drivers()) {
            map.put(driver.getName(), driver.getSeniorityNo());
        }
        return map;
    }

    static Map<LocalDate, Integer> quotaMap(List<LeaveQuota> quotas) {
        Map<LocalDate, Integer> map = new HashMap<>();
        for (LeaveQuota quota : quotas) {
            map.put(quota.getWorkDate(), quota.getQuota());
        }
        return map;
    }

    static List<LeaveRoundView> rounds(List<LeaveRound> rounds, OffsetDateTime now) {
        return rounds.stream()
                .map(round -> new LeaveRoundView(
                        round.getRoundNo(),
                        LeaveRules.toLocal(round.getOpenAt()),
                        LeaveRules.toLocal(round.getCloseAt()),
                        LeaveRules.toLocal(round.getConfirmedAt()),
                        round.getConfirmedByName(),
                        LeaveRules.stateOf(round, rounds, now)))
                .toList();
    }

    static LeaveRequestView request(LeaveRequest request, Map<String, Integer> seniority, LeaveBoard board) {
        return new LeaveRequestView(
                request.getId(),
                request.getEmployeeName(),
                seniority.get(request.getEmployeeName()),
                request.getWorkDate(),
                request.getRoundNo(),
                request.getLeaveType(),
                request.getBaseShift(),
                request.getStatus(),
                request.getMemo(),
                request.consumesQuota(),
                request.getStatus() == LeaveStatus.APPLIED ? board.projectedWin(request) : null,
                request.isComfortRecorded(),
                LeaveRules.toLocal(request.getCreatedAt()),
                LeaveRules.toLocal(request.getDecidedAt()),
                request.getDecidedByName());
    }
}

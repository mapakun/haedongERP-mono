package com.haedong.erp.domains.leave;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 한 달의 TO·신청 현황 계산 (DB 없이 계산만 — 단위 테스트 가능).
 *
 * <pre>
 * 자리(slots)   = 그날 TO − 앞 차수에서 확정된(WON) TO 차지 신청 수
 * 신청자        = 이번 차수에 신청(APPLIED)한 TO 차지 신청, 서열 순(번호가 작을수록 선배)
 * 남은 TO       = 자리 − 신청자 수   (화면 표시용, 음수면 초과)
 * 확정 예상     = 신청자 중 서열 순위가 자리 안에 드는 사람
 * </pre>
 * TO 를 차지하지 않는 신청(사전휴무, "휴" 날의 위로·연차)은 자리와 상관없이 확정된다.
 */
final class LeaveBoard {

    private final Map<LocalDate, Integer> quotas;
    private final List<LeaveRequest> requests;
    private final Map<String, Integer> seniority;

    /**
     * @param quotas    날짜 → TO (없으면 TO 미입력)
     * @param requests  그달의 신청 (상태 무관)
     * @param seniority 기사 이름 → 서열 번호
     */
    LeaveBoard(Map<LocalDate, Integer> quotas, List<LeaveRequest> requests, Map<String, Integer> seniority) {
        this.quotas = quotas;
        this.requests = requests;
        this.seniority = seniority;
    }

    /** 그날 TO (미입력이면 null) */
    Integer quota(LocalDate date) {
        return quotas.get(date);
    }

    /** roundNo 차수에서 나눌 수 있는 자리. TO 미입력이면 null */
    Integer slots(LocalDate date, int roundNo) {
        Integer quota = quotas.get(date);
        if (quota == null) {
            return null;
        }
        long used = requests.stream()
                .filter(r -> r.getStatus() == LeaveStatus.WON && r.consumesQuota())
                .filter(r -> r.getWorkDate().equals(date))
                .filter(r -> r.getRoundNo() >= 1 && r.getRoundNo() < roundNo)
                .count();
        return quota - (int) used;
    }

    /** roundNo 차수의 TO 차지 신청자 (서열 순, 같으면 먼저 넣은 순) */
    List<LeaveRequest> applicants(LocalDate date, int roundNo) {
        return requests.stream()
                .filter(r -> r.getStatus() == LeaveStatus.APPLIED && r.consumesQuota())
                .filter(r -> r.getWorkDate().equals(date) && r.getRoundNo() == roundNo)
                .sorted(Comparator.comparingInt((LeaveRequest r) -> seniorityOf(r.getEmployeeName()))
                        .thenComparing(LeaveRequest::getId))
                .toList();
    }

    /** 이 기사보다 서열이 높은(번호가 작은) 이번 차수 신청자 수 */
    int moreSeniorCount(String employeeName, LocalDate date, int roundNo) {
        int mine = seniorityOf(employeeName);
        return (int) applicants(date, roundNo).stream()
                .filter(r -> !r.getEmployeeName().equals(employeeName))
                .filter(r -> seniorityOf(r.getEmployeeName()) < mine)
                .count();
    }

    /**
     * 이 기사가 이 날 신청하면 들어갈 수 있는지: 앞선 서열 신청자가 자리보다 적어야 한다.
     * TO 미입력이면 들어갈 수 없다.
     */
    boolean canEnter(String employeeName, LocalDate date, int roundNo) {
        Integer slots = slots(date, roundNo);
        return slots != null && moreSeniorCount(employeeName, date, roundNo) < slots;
    }

    /** 지금 차수를 확정한다면 이 신청이 확정될지 */
    boolean projectedWin(LeaveRequest request) {
        if (!request.consumesQuota()) {
            return true;
        }
        Integer slots = slots(request.getWorkDate(), request.getRoundNo());
        if (slots == null) {
            return false;
        }
        int index = applicants(request.getWorkDate(), request.getRoundNo()).indexOf(request);
        return index >= 0 && index < slots;
    }

    private int seniorityOf(String employeeName) {
        // 서열이 없는 사람(퇴사·서열 삭제)은 맨 뒤
        return seniority.getOrDefault(employeeName, Integer.MAX_VALUE);
    }
}

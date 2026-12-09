package com.haedong.erp.domains.leave;

import com.haedong.erp.common.BusinessException;
import com.haedong.erp.domains.auth.LoginUser;
import com.haedong.erp.domains.comfortleave.ComfortLeaveService;
import com.haedong.erp.domains.duty.DutyService;
import com.haedong.erp.domains.duty.Shift;
import com.haedong.erp.domains.duty.dto.DutyCell;
import com.haedong.erp.domains.holiday.HolidayService;
import com.haedong.erp.domains.leave.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/** 기사 본인의 휴무 신청: 내 달력 조회, 신청, 취소 */
@Service
@RequiredArgsConstructor
public class LeaveService {

    private final LeaveMapper leaveMapper;
    private final DutyService dutyService;
    private final HolidayService holidayService;
    private final ComfortLeaveService comfortLeaveService;

    // ===================== 조회 =====================

    @Transactional(readOnly = true)
    public MyLeaveResponse my(int year, int month, LoginUser currentUser) {
        YearMonth yearMonth = LeaveRules.toYearMonth(year, month);
        LocalDate from = yearMonth.atDay(1);
        LocalDate to = yearMonth.atEndOfMonth();
        OffsetDateTime now = OffsetDateTime.now();
        String name = currentUser.getName();

        Map<String, Integer> seniority = LeaveViews.seniorityMap(dutyService);
        List<LeaveRound> rounds = leaveMapper.findRounds(from);
        Integer openRound = LeaveRules.openRound(rounds, now).map(LeaveRound::getRoundNo).orElse(null);

        Map<LocalDate, Integer> quotas = LeaveViews.quotaMap(leaveMapper.findQuotas(from, to));
        List<LeaveRequest> requests = leaveMapper.findRequests(from, to);
        LeaveBoard board = new LeaveBoard(quotas, requests, seniority);

        Map<LocalDate, String> holidays = holidayService.namesBetween(from, to);
        Set<LocalDate> forbidden = leaveMapper.findForbidden(from, to).stream()
                .map(LeaveForbidden::getWorkDate)
                .collect(Collectors.toSet());
        List<DutyCell> cells = dutyService.monthCells(List.of(name), yearMonth).get(name);

        List<MyLeaveDayView> days = new ArrayList<>();
        for (LocalDate date : from.datesUntil(to.plusDays(1)).toList()) {
            Integer slots = null;
            Integer applicants = null;
            Integer myRank = null;
            Boolean canEnter = null;
            if (openRound != null) {
                slots = board.slots(date, openRound);
                applicants = board.applicants(date, openRound).size();
                myRank = board.moreSeniorCount(name, date, openRound) + 1;
                canEnter = board.canEnter(name, date, openRound);
            }
            days.add(new MyLeaveDayView(date, cells.get(date.getDayOfMonth() - 1).shift(), holidays.get(date),
                    forbidden.contains(date), quotas.get(date), slots, applicants, myRank, canEnter));
        }

        List<LeaveRequest> mine = requests.stream().filter(r -> r.getEmployeeName().equals(name)).toList();
        List<Integer> blockedRounds = leaveMapper.findBlocks(from).stream()
                .filter(block -> block.getEmployeeName().equals(name))
                .map(LeaveBlock::getRoundNo)
                .toList();
        int selectCount = (int) mine.stream()
                .filter(r -> r.getLeaveType() == LeaveType.SELECT && r.getStatus().isActive())
                .count();

        return new MyLeaveResponse(year, month, yearMonth.lengthOfMonth(), name, seniority.get(name), openRound,
                LeaveViews.rounds(rounds, now), blockedRounds, comfortAvailable(name, from), selectCount, days,
                mine.stream().map(r -> LeaveViews.request(r, seniority, board)).toList());
    }

    // ===================== 신청 =====================

    /**
     * 지금 열린 차수에 신청한다. 종류가 차수를 정한다 (1차 선택, 2차 위로, 3차 연차·결근).
     * 확정은 마감 후 서열 순이지만, 앞선 서열 신청자만으로 자리가 다 찬 날은 애초에 신청을 받지 않는다.
     */
    @Transactional
    public void apply(LeaveApplyRequest request, LoginUser currentUser) {
        String name = currentUser.getName();
        LocalDate date = request.workDate();
        LeaveType type = request.leaveType();
        YearMonth yearMonth = YearMonth.from(date);
        LocalDate from = yearMonth.atDay(1);
        LocalDate to = yearMonth.atEndOfMonth();

        if (type == LeaveType.PRE) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "사전휴무는 관리자가 입력합니다.");
        }
        Map<String, Integer> seniority = LeaveViews.seniorityMap(dutyService);
        if (!seniority.containsKey(name)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "서열이 있는 전속기사만 휴무를 신청할 수 있습니다.");
        }

        // 같은 차수의 신청·취소·확정이 동시에 끼어들지 않게 차수 줄을 잠근다
        int roundNo = type.roundNo();
        if (leaveMapper.lockRound(from, roundNo) == null) {
            throw new BusinessException(HttpStatus.CONFLICT, roundNo + "차 신청 일정이 아직 없습니다.");
        }
        requireOpen(from, roundNo);
        if (leaveMapper.existsBlock(from, roundNo, name)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "이번 달 " + roundNo + "차 신청이 막혀 있습니다. 관리자에게 문의해 주세요.");
        }

        Shift shift = dutyService.monthCells(List.of(name), yearMonth).get(name).get(date.getDayOfMonth() - 1).shift();
        if (shift == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "근무표가 설정되지 않은 날입니다. 관리자에게 문의해 주세요.");
        }
        if (leaveMapper.existsActiveRequest(name, date)) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 휴무를 신청한 날입니다.");
        }

        List<LeaveRequest> requests = leaveMapper.findRequests(from, to);
        checkTypeRule(type, shift, name, date, requests);

        // "휴" 날의 위로·연차는 TO 를 차지하지 않으므로 자리 검사를 하지 않는다
        if (shift != Shift.OFF) {
            LeaveBoard board = new LeaveBoard(LeaveViews.quotaMap(leaveMapper.findQuotas(from, to)), requests,
                    seniority);
            Integer slots = board.slots(date, roundNo);
            if (slots == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "이 날은 TO 가 정해지지 않아 신청할 수 없습니다.");
            }
            int moreSenior = board.moreSeniorCount(name, date, roundNo);
            if (moreSenior >= slots) {
                throw new BusinessException(HttpStatus.CONFLICT,
                        "서열상 이 날은 들어갈 수 없습니다. (남은 자리 " + Math.max(slots, 0)
                                + ", 나보다 앞선 신청 " + moreSenior + "명)");
            }
        }

        leaveMapper.insertRequest(name, date, roundNo, type, shift, LeaveStatus.APPLIED, null,
                currentUser.getId(), null);
    }

    /** 종류별 규칙 (1차 개수·오후 조합, 공휴일·금지일, "휴" 날, 위로 잔여) */
    private void checkTypeRule(LeaveType type, Shift shift, String name, LocalDate date,
                               List<LeaveRequest> requests) {
        switch (type) {
            case SELECT -> {
                List<Shift> existing = requests.stream()
                        .filter(r -> r.getEmployeeName().equals(name))
                        .filter(r -> r.getLeaveType() == LeaveType.SELECT && r.getStatus().isActive())
                        .map(LeaveRequest::getBaseShift)
                        .toList();
                LeaveRules.selectViolation(shift, existing).ifPresent(message -> {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, message);
                });
            }
            case COMFORT -> {
                requireNotForbidden(date, "위로휴무");
                Integer available = comfortAvailable(name, date);
                if (available == null) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "위로휴가 대상자가 아닙니다. 관리자에게 문의해 주세요.");
                }
                if (available <= 0) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "남은 위로휴가가 없습니다.");
                }
            }
            case ANNUAL -> requireNotForbidden(date, "연차");
            case ABSENCE -> {
                if (shift == Shift.OFF) {
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "원래 휴무인 날에는 결근을 넣을 수 없습니다.");
                }
            }
            case PRE -> throw new IllegalStateException();
        }
    }

    private void requireNotForbidden(LocalDate date, String label) {
        if (!holidayService.namesBetween(date, date).isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "공휴일에는 " + label + "를 넣을 수 없습니다.");
        }
        if (!leaveMapper.findForbidden(date, date).isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "이 날은 " + label + " 금지일입니다.");
        }
    }

    // ===================== 취소 =====================

    /** 본인 신청을 취소한다. 그 차수 신청 기간 안에서, 아직 확정 전(APPLIED)인 신청만 */
    @Transactional
    public void cancel(Long id, LoginUser currentUser) {
        LeaveRequest found = leaveMapper.findRequest(id);
        if (found == null || !found.getEmployeeName().equals(currentUser.getName())) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "신청을 찾을 수 없습니다.");
        }
        LocalDate leaveMonth = found.getWorkDate().withDayOfMonth(1);
        if (found.getRoundNo() == 0 || leaveMapper.lockRound(leaveMonth, found.getRoundNo()) == null) {
            throw new BusinessException(HttpStatus.CONFLICT, "취소할 수 없는 신청입니다.");
        }
        requireOpen(leaveMonth, found.getRoundNo());

        LeaveRequest locked = leaveMapper.lockRequest(id);
        if (locked.getStatus() != LeaveStatus.APPLIED) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 처리된 신청이라 취소할 수 없습니다.");
        }
        leaveMapper.updateStatus(id, LeaveStatus.CANCELED, currentUser.getId(), null);
    }

    // ===================== 도우미 =====================

    private void requireOpen(LocalDate leaveMonth, int roundNo) {
        List<LeaveRound> rounds = leaveMapper.findRounds(leaveMonth);
        LeaveRound round = rounds.stream().filter(r -> r.getRoundNo() == roundNo).findFirst().orElseThrow();
        RoundState state = LeaveRules.stateOf(round, rounds, OffsetDateTime.now());
        String message = switch (state) {
            case OPEN -> null;
            case BEFORE_OPEN -> roundNo + "차 신청은 아직 열리지 않았습니다.";
            case WAITING_PREVIOUS -> "앞 차수 확정이 끝나야 " + roundNo + "차 신청을 받을 수 있습니다.";
            case CLOSED, CONFIRMED -> roundNo + "차 신청 기간이 끝났습니다.";
        };
        if (message != null) {
            throw new BusinessException(HttpStatus.CONFLICT, message);
        }
    }

    /**
     * 더 넣을 수 있는 위로 개수 = 위로휴가 메뉴의 잔여 − 아직 기록되지 않은 살아 있는 2차 신청.
     * (관리자가 위로휴가 메뉴에 같은 날짜로 사용을 기록하면 그 신청은 잔여 쪽에 이미 반영된 것으로 본다)
     * 위로휴가 대상자가 아니면 null
     */
    private Integer comfortAvailable(String name, LocalDate date) {
        return comfortLeaveService.balanceOn(name, date)
                .map(balance -> balance.remaining()
                        - leaveMapper.countUnrecordedComfort(name, balance.from(), balance.to()))
                .orElse(null);
    }
}

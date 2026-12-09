package com.haedong.erp.domains.leave;

import com.haedong.erp.common.BusinessException;
import com.haedong.erp.common.NameNormalizer;
import com.haedong.erp.domains.auth.LoginUser;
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
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/** 휴무신청 관리 (관리자): 일정, TO, 금지일, Block, 사전휴무, 반려, 차수 확정 */
@Service
@RequiredArgsConstructor
public class LeaveAdminService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M/d");

    private final LeaveMapper leaveMapper;
    private final DutyService dutyService;
    private final HolidayService holidayService;

    // ===================== 조회 =====================

    @Transactional(readOnly = true)
    public LeaveAdminResponse month(int year, int month) {
        YearMonth yearMonth = LeaveRules.toYearMonth(year, month);
        LocalDate from = yearMonth.atDay(1);
        LocalDate to = yearMonth.atEndOfMonth();
        OffsetDateTime now = OffsetDateTime.now();

        List<LeaveRound> rounds = leaveMapper.findRounds(from);
        Map<String, Integer> seniority = LeaveViews.seniorityMap(dutyService);
        Map<LocalDate, Integer> quotas = LeaveViews.quotaMap(leaveMapper.findQuotas(from, to));
        List<LeaveRequest> requests = leaveMapper.findRequests(from, to);
        LeaveBoard board = new LeaveBoard(quotas, requests, seniority);

        Map<LocalDate, String> holidays = holidayService.namesBetween(from, to);
        Map<LocalDate, LeaveForbidden> forbidden = leaveMapper.findForbidden(from, to).stream()
                .collect(Collectors.toMap(LeaveForbidden::getWorkDate, f -> f));

        List<LeaveDayView> days = from.datesUntil(to.plusDays(1))
                .map(date -> new LeaveDayView(
                        date,
                        holidays.get(date),
                        forbidden.containsKey(date),
                        forbidden.containsKey(date) ? forbidden.get(date).getMemo() : null,
                        quotas.get(date)))
                .toList();

        List<LeaveRequestView> requestViews = requests.stream()
                .map(request -> LeaveViews.request(request, seniority, board))
                .toList();

        return new LeaveAdminResponse(year, month, yearMonth.lengthOfMonth(),
                LeaveViews.rounds(rounds, now), days, leaveMapper.findBlocks(from), requestViews);
    }

    // ===================== 차수 일정 =====================

    /**
     * 그달 차수 일정을 통째로 저장한다. 빠진 차수는 지우되, 신청이 있거나 확정된 차수는 지울 수 없다.
     * 다음 차수 오픈은 앞 차수 마감 이후여야 한다.
     */
    @Transactional
    public void saveRounds(int year, int month, RoundSaveRequest request) {
        YearMonth yearMonth = LeaveRules.toYearMonth(year, month);
        LocalDate from = yearMonth.atDay(1);
        LocalDate to = yearMonth.atEndOfMonth();

        List<RoundSaveRequest.Item> items = request.rounds().stream()
                .sorted(Comparator.comparing(RoundSaveRequest.Item::roundNo))
                .toList();
        Set<Integer> roundNos = new HashSet<>();
        RoundSaveRequest.Item previous = null;
        for (RoundSaveRequest.Item item : items) {
            if (!roundNos.add(item.roundNo())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, item.roundNo() + "차가 두 번 들어 있습니다.");
            }
            if (!item.closeAt().isAfter(item.openAt())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, item.roundNo() + "차 마감은 오픈보다 늦어야 합니다.");
            }
            if (previous != null && item.openAt().isBefore(previous.closeAt())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST,
                        item.roundNo() + "차 오픈은 " + previous.roundNo() + "차 마감 이후여야 합니다.");
            }
            previous = item;
        }

        for (LeaveRound existing : leaveMapper.findRounds(from)) {
            if (roundNos.contains(existing.getRoundNo())) {
                continue;
            }
            if (existing.getConfirmedAt() != null
                    || leaveMapper.countRequestsInRound(from, to, existing.getRoundNo()) > 0) {
                throw new BusinessException(HttpStatus.BAD_REQUEST,
                        existing.getRoundNo() + "차는 신청 기록이 있어 일정을 지울 수 없습니다.");
            }
            leaveMapper.deleteRound(from, existing.getRoundNo());
        }

        for (RoundSaveRequest.Item item : items) {
            leaveMapper.upsertRound(from, item.roundNo(),
                    LeaveRules.toOffset(item.openAt()), LeaveRules.toOffset(item.closeAt()));
        }
    }

    // ===================== TO =====================

    @Transactional
    public void saveQuotas(int year, int month, QuotaSaveRequest request, LoginUser currentUser) {
        YearMonth yearMonth = LeaveRules.toYearMonth(year, month);
        for (QuotaSaveRequest.Item item : request.items()) {
            requireInMonth(item.workDate(), yearMonth);
            if (item.quota() == null) {
                leaveMapper.deleteQuota(item.workDate());
            } else {
                leaveMapper.upsertQuota(item.workDate(), item.quota(), currentUser.getId());
            }
        }
    }

    // ===================== 금지일 =====================

    @Transactional
    public void addForbidden(ForbiddenCreateRequest request, LoginUser currentUser) {
        String memo = request.memo() == null || request.memo().isBlank() ? null : request.memo().strip();
        if (leaveMapper.insertForbidden(request.workDate(), memo, currentUser.getId()) == 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 금지일입니다: " + request.workDate());
        }
    }

    @Transactional
    public void deleteForbidden(LocalDate workDate) {
        if (leaveMapper.deleteForbidden(workDate) == 0) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "금지일이 아닙니다: " + workDate);
        }
    }

    // ===================== Block =====================

    @Transactional
    public void saveBlocks(int year, int month, BlockSaveRequest request, LoginUser currentUser) {
        LocalDate leaveMonth = LeaveRules.toYearMonth(year, month).atDay(1);

        List<LeaveBlock> blocks = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (BlockSaveRequest.Item item : request.items()) {
            String name = NameNormalizer.normalize(item.employeeName());
            if (!keys.add(item.roundNo() + ":" + name)) {
                throw new BusinessException(HttpStatus.BAD_REQUEST,
                        "같은 기사·차수가 두 번 들어 있습니다: " + name + " " + item.roundNo() + "차");
            }
            String memo = item.memo() == null || item.memo().isBlank() ? null : item.memo().strip();
            blocks.add(new LeaveBlock(item.roundNo(), name, memo));
        }
        requireDrivers(blocks.stream().map(LeaveBlock::getEmployeeName).collect(Collectors.toSet()));

        leaveMapper.deleteBlocks(leaveMonth);
        if (!blocks.isEmpty()) {
            leaveMapper.insertBlocks(leaveMonth, blocks, currentUser.getId());
        }
    }

    // ===================== 사전휴무 =====================

    /**
     * 사전휴무 입력: 바로 확정(WON) 상태로, TO 를 차지하지 않는다.
     * 원래 "휴"인 날은 건너뛴다(기간으로 한꺼번에 넣는 경우를 위해). 이미 살아 있는 신청이 있는 날이 있으면 409.
     */
    @Transactional
    public PreLeaveResult createPreLeaves(int year, int month, PreLeaveCreateRequest request, LoginUser currentUser) {
        YearMonth yearMonth = LeaveRules.toYearMonth(year, month);
        String name = NameNormalizer.normalize(request.employeeName());
        requireDrivers(Set.of(name));

        List<LocalDate> dates = request.dates().stream().distinct().sorted().toList();
        dates.forEach(date -> requireInMonth(date, yearMonth));

        List<DutyCell> cells = dutyService.monthCells(List.of(name), yearMonth).get(name);
        List<LocalDate> unset = new ArrayList<>();
        List<LocalDate> conflicts = new ArrayList<>();
        List<LocalDate> skipped = new ArrayList<>();
        List<LocalDate> targets = new ArrayList<>();
        for (LocalDate date : dates) {
            Shift shift = cells.get(date.getDayOfMonth() - 1).shift();
            if (shift == null) {
                unset.add(date);
            } else if (shift == Shift.OFF) {
                skipped.add(date);
            } else if (leaveMapper.existsActiveRequest(name, date)) {
                conflicts.add(date);
            } else {
                targets.add(date);
            }
        }
        if (!unset.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "근무표가 설정되지 않은 날이 있습니다: " + days(unset));
        }
        if (!conflicts.isEmpty()) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 휴무 신청이 있는 날이 있습니다: " + days(conflicts));
        }

        String memo = request.memo() == null || request.memo().isBlank() ? null : request.memo().strip();
        for (LocalDate date : targets) {
            Shift shift = cells.get(date.getDayOfMonth() - 1).shift();
            leaveMapper.insertRequest(name, date, LeaveType.PRE.roundNo(), LeaveType.PRE, shift, LeaveStatus.WON,
                    memo, currentUser.getId(), currentUser.getId());
        }
        return new PreLeaveResult(targets.size(), skipped);
    }

    // ===================== 반려 =====================

    /** 신청·확정 상태의 신청을 반려한다. 반려하면 근무표 표시가 바로 사라지고 그 자리(TO)가 빈다 */
    @Transactional
    public void reject(Long id, RejectRequest request, LoginUser currentUser) {
        LeaveRequest found = leaveMapper.findRequest(id);
        if (found == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "신청을 찾을 수 없습니다.");
        }
        // 차수 확정과 동시에 일어나지 않게 차수 → 신청 순서로 잠근다 (확정도 같은 순서)
        if (found.getRoundNo() > 0) {
            leaveMapper.lockRound(found.getWorkDate().withDayOfMonth(1), found.getRoundNo());
        }
        LeaveRequest locked = leaveMapper.lockRequest(id);
        if (!locked.getStatus().isActive()) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 처리된 신청입니다.");
        }
        String memo = request == null || request.memo() == null || request.memo().isBlank()
                ? null : request.memo().strip();
        leaveMapper.updateStatus(id, LeaveStatus.REJECTED, currentUser.getId(), memo);
    }

    // ===================== 차수 확정 =====================

    /**
     * 마감된 차수를 확정한다: 날짜마다 서열 순으로 자리 안에 든 신청은 확정, 밖이면 탈락.
     * TO 를 차지하지 않는 신청("휴" 날의 위로·연차)은 모두 확정. 앞 차수가 먼저 확정되어 있어야 한다.
     */
    @Transactional
    public ConfirmResult confirm(int year, int month, int roundNo, LoginUser currentUser) {
        YearMonth yearMonth = LeaveRules.toYearMonth(year, month);
        LocalDate from = yearMonth.atDay(1);
        LocalDate to = yearMonth.atEndOfMonth();

        if (leaveMapper.lockRound(from, roundNo) == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, roundNo + "차 일정이 없습니다.");
        }
        List<LeaveRound> rounds = leaveMapper.findRounds(from);
        LeaveRound round = rounds.stream().filter(r -> r.getRoundNo() == roundNo).findFirst().orElseThrow();
        RoundState state = LeaveRules.stateOf(round, rounds, OffsetDateTime.now());
        if (state == RoundState.CONFIRMED) {
            throw new BusinessException(HttpStatus.CONFLICT, roundNo + "차는 이미 확정했습니다.");
        }
        if (state != RoundState.CLOSED) {
            throw new BusinessException(HttpStatus.CONFLICT, roundNo + "차는 마감 후에 확정할 수 있습니다.");
        }
        if (!LeaveRules.previousConfirmed(roundNo, rounds)) {
            throw new BusinessException(HttpStatus.CONFLICT, "앞 차수를 먼저 확정해 주세요.");
        }

        List<LeaveRequest> requests = leaveMapper.findRequests(from, to);
        LeaveBoard board = new LeaveBoard(LeaveViews.quotaMap(leaveMapper.findQuotas(from, to)), requests,
                LeaveViews.seniorityMap(dutyService));
        List<Long> won = new ArrayList<>();
        List<Long> lost = new ArrayList<>();
        for (LeaveRequest request : requests) {
            if (request.getRoundNo() != roundNo || request.getStatus() != LeaveStatus.APPLIED) {
                continue;
            }
            (board.projectedWin(request) ? won : lost).add(request.getId());
        }
        if (!won.isEmpty()) {
            leaveMapper.updateStatuses(won, LeaveStatus.WON, currentUser.getId());
        }
        if (!lost.isEmpty()) {
            leaveMapper.updateStatuses(lost, LeaveStatus.LOST, currentUser.getId());
        }
        leaveMapper.confirmRound(from, roundNo, currentUser.getId());
        return new ConfirmResult(won.size(), lost.size());
    }

    // ===================== 직원 이름 변경 =====================

    /** 직원 이름이 바뀌면 휴무 신청·Block 의 이름도 함께 바꾼다 (FK 없이 이름으로 연결하므로) */
    @Transactional
    public void renameEmployee(String oldName, String newName) {
        leaveMapper.renameRequests(oldName, newName);
        leaveMapper.renameBlocks(oldName, newName);
    }

    // ===================== 도우미 =====================

    private void requireDrivers(Set<String> names) {
        Set<String> drivers = LeaveViews.seniorityMap(dutyService).keySet();
        List<String> notDrivers = names.stream().filter(name -> !drivers.contains(name)).sorted().toList();
        if (!notDrivers.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "전속기사가 아닌 직원이 있습니다: " + String.join(", ", notDrivers));
        }
    }

    private static void requireInMonth(LocalDate date, YearMonth yearMonth) {
        if (!YearMonth.from(date).equals(yearMonth)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "이 달의 날짜가 아닙니다: " + date);
        }
    }

    private static String days(List<LocalDate> dates) {
        return dates.stream().map(DAY::format).collect(Collectors.joining(", "));
    }
}

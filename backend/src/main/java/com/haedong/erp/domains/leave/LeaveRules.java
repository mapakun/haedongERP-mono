package com.haedong.erp.domains.leave;

import com.haedong.erp.common.BusinessException;
import com.haedong.erp.domains.duty.Shift;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/** 휴무신청 공통 규칙 (DB 없이 계산만) */
final class LeaveRules {

    /** 신청 일정은 한국 시간으로 입력·표시한다 */
    static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    /** 1차 선택휴무 한 달 최대 개수 */
    static final int SELECT_LIMIT = 2;

    private LeaveRules() {
    }

    static YearMonth toYearMonth(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "연월이 올바르지 않습니다.");
        }
        return YearMonth.of(year, month);
    }

    static LocalDateTime toLocal(OffsetDateTime value) {
        return value == null ? null : value.atZoneSameInstant(ZONE).toLocalDateTime();
    }

    static OffsetDateTime toOffset(LocalDateTime value) {
        return value.atZone(ZONE).toOffsetDateTime();
    }

    /**
     * 차수 상태. 앞 차수(일정이 있는 것)가 모두 확정되어야 신청을 받는다
     * — 앞 차수 확정 인원이 정해져야 남은 TO 를 계산할 수 있기 때문.
     */
    static RoundState stateOf(LeaveRound round, List<LeaveRound> rounds, OffsetDateTime now) {
        if (round.getConfirmedAt() != null) {
            return RoundState.CONFIRMED;
        }
        if (now.isBefore(round.getOpenAt())) {
            return RoundState.BEFORE_OPEN;
        }
        if (now.isBefore(round.getCloseAt())) {
            return previousConfirmed(round.getRoundNo(), rounds) ? RoundState.OPEN : RoundState.WAITING_PREVIOUS;
        }
        return RoundState.CLOSED;
    }

    static boolean previousConfirmed(int roundNo, List<LeaveRound> rounds) {
        return rounds.stream()
                .filter(other -> other.getRoundNo() < roundNo)
                .allMatch(other -> other.getConfirmedAt() != null);
    }

    /** 지금 신청을 받는 차수 (없으면 빈 값) */
    static Optional<LeaveRound> openRound(List<LeaveRound> rounds, OffsetDateTime now) {
        return rounds.stream()
                .filter(round -> stateOf(round, rounds, now) == RoundState.OPEN)
                .findFirst();
    }

    /**
     * 1차 선택휴무 규칙: 한 달 최대 2개, 오후 근무 두 날은 함께 고를 수 없다 (오전+오전, 오전+오후는 가능).
     * "휴" 날에는 넣을 수 없다.
     *
     * @param existing 그달 이미 살아 있는 선택휴무들의 원래 근무
     * @return 어기면 이유, 괜찮으면 빈 값
     */
    static Optional<String> selectViolation(Shift newShift, List<Shift> existing) {
        if (newShift == Shift.OFF) {
            return Optional.of("원래 휴무인 날에는 선택휴무를 넣을 수 없습니다.");
        }
        if (existing.size() >= SELECT_LIMIT) {
            return Optional.of("선택휴무는 한 달에 " + SELECT_LIMIT + "개까지입니다.");
        }
        if (newShift == Shift.AFTERNOON && existing.contains(Shift.AFTERNOON)) {
            return Optional.of("오후 근무 두 날은 함께 선택휴무로 넣을 수 없습니다.");
        }
        return Optional.empty();
    }
}

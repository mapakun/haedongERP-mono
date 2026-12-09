package com.haedong.erp.domains.leave;

import com.haedong.erp.domains.duty.Shift;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static com.haedong.erp.domains.duty.Shift.AFTERNOON;
import static com.haedong.erp.domains.duty.Shift.MORNING;
import static com.haedong.erp.domains.duty.Shift.OFF;
import static org.assertj.core.api.Assertions.assertThat;

/** TO·서열 계산과 차수 상태, 1차 규칙 (DB 없이) */
class LeaveBoardTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 3);
    // 서열: 선배 1 → 후배 4
    private static final Map<String, Integer> SENIORITY = Map.of("가", 1, "나", 2, "다", 3, "라", 4);

    private static LeaveRequest request(long id, String name, LeaveType type, Shift shift, LeaveStatus status) {
        return new LeaveRequest(id, name, DAY, type, shift, status);
    }

    @Test
    void 자리는_TO에서_앞_차수_확정_인원을_뺀다() {
        List<LeaveRequest> requests = List.of(
                request(1, "가", LeaveType.SELECT, MORNING, LeaveStatus.WON),
                request(2, "나", LeaveType.SELECT, MORNING, LeaveStatus.LOST),
                request(3, "다", LeaveType.PRE, MORNING, LeaveStatus.WON),        // 사전휴무는 TO 와 무관
                request(4, "라", LeaveType.COMFORT, OFF, LeaveStatus.WON));       // "휴" 날 위로는 TO 와 무관
        LeaveBoard board = new LeaveBoard(Map.of(DAY, 3), requests, SENIORITY);

        assertThat(board.slots(DAY, 1)).isEqualTo(3);
        assertThat(board.slots(DAY, 2)).isEqualTo(2);
        assertThat(board.slots(DAY, 3)).isEqualTo(2);
    }

    @Test
    void TO_미입력이면_자리가_없고_들어갈_수_없다() {
        LeaveBoard board = new LeaveBoard(Map.of(), List.of(), SENIORITY);

        assertThat(board.slots(DAY, 1)).isNull();
        assertThat(board.canEnter("가", DAY, 1)).isFalse();
    }

    @Test
    void 신청_순서가_아니라_서열_순으로_자리_안에_든다() {
        // 후배 라가 먼저(id 1) 신청했어도 선배 둘이 들어오면 TO 2 에서 밀린다
        LeaveRequest late = request(1, "라", LeaveType.SELECT, MORNING, LeaveStatus.APPLIED);
        LeaveRequest senior1 = request(2, "가", LeaveType.SELECT, AFTERNOON, LeaveStatus.APPLIED);
        LeaveRequest senior2 = request(3, "나", LeaveType.SELECT, MORNING, LeaveStatus.APPLIED);
        LeaveBoard board = new LeaveBoard(Map.of(DAY, 2), List.of(late, senior1, senior2), SENIORITY);

        assertThat(board.applicants(DAY, 1)).containsExactly(senior1, senior2, late);
        assertThat(board.projectedWin(senior1)).isTrue();
        assertThat(board.projectedWin(senior2)).isTrue();
        assertThat(board.projectedWin(late)).isFalse();
    }

    @Test
    void 앞선_서열만으로_자리가_차면_신청할_수_없다() {
        List<LeaveRequest> requests = List.of(
                request(1, "가", LeaveType.SELECT, MORNING, LeaveStatus.APPLIED),
                request(2, "나", LeaveType.SELECT, MORNING, LeaveStatus.APPLIED));
        LeaveBoard board = new LeaveBoard(Map.of(DAY, 2), requests, SENIORITY);

        assertThat(board.canEnter("다", DAY, 1)).isFalse();   // 앞선 2명 = 자리 2
        assertThat(board.moreSeniorCount("다", DAY, 1)).isEqualTo(2);
        assertThat(board.canEnter("가", DAY, 1)).isTrue();    // 가장 선배는 항상 들어간다
    }

    @Test
    void TO를_차지하지_않는_신청은_항상_확정_예상() {
        LeaveRequest offDay = request(1, "라", LeaveType.ANNUAL, OFF, LeaveStatus.APPLIED);
        LeaveBoard board = new LeaveBoard(Map.of(DAY, 0), List.of(offDay), SENIORITY);

        assertThat(board.projectedWin(offDay)).isTrue();
        assertThat(board.applicants(DAY, 3)).isEmpty();
    }

    @Test
    void 차수는_앞_차수가_확정되어야_열린다() {
        OffsetDateTime now = OffsetDateTime.of(2026, 11, 25, 12, 0, 0, 0, ZoneOffset.ofHours(9));
        LeaveRound first = new LeaveRound(1, now.minusDays(5), now.minusDays(3), null);
        LeaveRound second = new LeaveRound(2, now.minusDays(1), now.plusDays(1), null);
        List<LeaveRound> rounds = List.of(first, second);

        assertThat(LeaveRules.stateOf(first, rounds, now)).isEqualTo(RoundState.CLOSED);
        assertThat(LeaveRules.stateOf(second, rounds, now)).isEqualTo(RoundState.WAITING_PREVIOUS);
        assertThat(LeaveRules.openRound(rounds, now)).isEmpty();

        LeaveRound confirmedFirst = new LeaveRound(1, now.minusDays(5), now.minusDays(3), now.minusDays(2));
        List<LeaveRound> afterConfirm = List.of(confirmedFirst, second);
        assertThat(LeaveRules.stateOf(second, afterConfirm, now)).isEqualTo(RoundState.OPEN);
        assertThat(LeaveRules.openRound(afterConfirm, now)).contains(second);
    }

    @Test
    void 선택휴무는_한_달_2개이고_오후_두_날은_안_된다() {
        assertThat(LeaveRules.selectViolation(AFTERNOON, List.of())).isEmpty();
        assertThat(LeaveRules.selectViolation(MORNING, List.of(MORNING))).isEmpty();
        assertThat(LeaveRules.selectViolation(AFTERNOON, List.of(MORNING))).isEmpty();
        assertThat(LeaveRules.selectViolation(MORNING, List.of(AFTERNOON))).isEmpty();

        assertThat(LeaveRules.selectViolation(AFTERNOON, List.of(AFTERNOON))).isPresent();
        assertThat(LeaveRules.selectViolation(MORNING, List.of(MORNING, AFTERNOON))).isPresent();
        assertThat(LeaveRules.selectViolation(OFF, List.of())).isPresent();
    }
}

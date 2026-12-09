package com.haedong.erp.domains.leave.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 사전휴무 입력 결과.
 *
 * @param created         만든 건수
 * @param skippedOffDates 원래 "휴"라서 건너뛴 날짜 (기간으로 한꺼번에 넣을 때 휴무일은 자동으로 뺀다)
 */
public record PreLeaveResult(int created, List<LocalDate> skippedOffDates) {
}

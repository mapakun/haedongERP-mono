package com.haedong.erp.domains.leave;

import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** 공휴일 외에 관리자가 추가로 정한 금지일 (hd_leave_forbidden) — 위로·연차를 넣을 수 없다 */
@Getter
@NoArgsConstructor
public class LeaveForbidden {

    private LocalDate workDate;
    private String memo;
}

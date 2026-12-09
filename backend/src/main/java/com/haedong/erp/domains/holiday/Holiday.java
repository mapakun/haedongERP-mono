package com.haedong.erp.domains.holiday;

import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** 공휴일 하나 (법정·대체·임시공휴일을 관리자가 직접 입력) */
@Getter
@NoArgsConstructor
public class Holiday {

    private LocalDate holidayDate;
    private String name;
}

package com.haedong.erp.domains.holiday;

import com.haedong.erp.domains.auth.LoginUser;
import com.haedong.erp.domains.holiday.dto.HolidaySaveRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** 공휴일 API. 조회는 로그인한 누구나, 등록·삭제는 관리자 이상 (SecurityConfig) */
@RestController
@RequestMapping("/api/holidays")
@RequiredArgsConstructor
public class HolidayController {

    private final HolidayService holidayService;

    @GetMapping
    public List<Holiday> list(@RequestParam int year) {
        return holidayService.findYear(year);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@Valid @RequestBody HolidaySaveRequest request,
                       @AuthenticationPrincipal LoginUser loginUser) {
        holidayService.create(request, loginUser);
    }

    @DeleteMapping("/{holidayDate}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate holidayDate) {
        holidayService.delete(holidayDate);
    }
}

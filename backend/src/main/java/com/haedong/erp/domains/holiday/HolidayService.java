package com.haedong.erp.domains.holiday;

import com.haedong.erp.common.BusinessException;
import com.haedong.erp.domains.auth.LoginUser;
import com.haedong.erp.domains.holiday.dto.HolidaySaveRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 공휴일 달력. 휴무신청(위로·연차 금지)과 이후 시간표 형태 결정에서 같이 쓴다 */
@Service
@RequiredArgsConstructor
public class HolidayService {

    private final HolidayMapper holidayMapper;

    @Transactional(readOnly = true)
    public List<Holiday> findYear(int year) {
        if (year < 2000 || year > 2100) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "조회할 연도가 올바르지 않습니다.");
        }
        return holidayMapper.findBetween(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    /** 기간 안의 공휴일: 날짜 → 이름 */
    @Transactional(readOnly = true)
    public Map<LocalDate, String> namesBetween(LocalDate from, LocalDate to) {
        Map<LocalDate, String> names = new LinkedHashMap<>();
        for (Holiday holiday : holidayMapper.findBetween(from, to)) {
            names.put(holiday.getHolidayDate(), holiday.getName());
        }
        return names;
    }

    @Transactional
    public void create(HolidaySaveRequest request, LoginUser currentUser) {
        int inserted = holidayMapper.insert(request.holidayDate(), request.name().strip(), currentUser.getId());
        if (inserted == 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 등록된 공휴일입니다: " + request.holidayDate());
        }
    }

    @Transactional
    public void delete(LocalDate holidayDate) {
        if (holidayMapper.delete(holidayDate) == 0) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "등록되지 않은 공휴일입니다: " + holidayDate);
        }
    }
}

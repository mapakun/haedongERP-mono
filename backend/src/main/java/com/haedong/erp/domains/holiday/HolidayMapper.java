package com.haedong.erp.domains.holiday;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface HolidayMapper {

    List<Holiday> findBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 이미 있는 날짜면 0 */
    int insert(@Param("holidayDate") LocalDate holidayDate, @Param("name") String name,
               @Param("createdBy") Long createdBy);

    int delete(@Param("holidayDate") LocalDate holidayDate);
}

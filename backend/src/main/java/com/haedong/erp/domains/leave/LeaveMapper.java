package com.haedong.erp.domains.leave;

import com.haedong.erp.domains.duty.Shift;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

@Mapper
public interface LeaveMapper {

    // ========== 차수 일정 ==========

    List<LeaveRound> findRounds(@Param("leaveMonth") LocalDate leaveMonth);

    /** 신청·취소·확정이 동시에 일어나지 않게 차수 줄을 잠근다 (일정이 없으면 null) */
    Integer lockRound(@Param("leaveMonth") LocalDate leaveMonth, @Param("roundNo") int roundNo);

    void upsertRound(@Param("leaveMonth") LocalDate leaveMonth, @Param("roundNo") int roundNo,
                     @Param("openAt") OffsetDateTime openAt, @Param("closeAt") OffsetDateTime closeAt);

    void deleteRound(@Param("leaveMonth") LocalDate leaveMonth, @Param("roundNo") int roundNo);

    void confirmRound(@Param("leaveMonth") LocalDate leaveMonth, @Param("roundNo") int roundNo,
                      @Param("confirmedBy") Long confirmedBy);

    int countRequestsInRound(@Param("from") LocalDate from, @Param("to") LocalDate to,
                             @Param("roundNo") int roundNo);

    // ========== TO ==========

    List<LeaveQuota> findQuotas(@Param("from") LocalDate from, @Param("to") LocalDate to);

    void upsertQuota(@Param("workDate") LocalDate workDate, @Param("quota") int quota,
                     @Param("updatedBy") Long updatedBy);

    void deleteQuota(@Param("workDate") LocalDate workDate);

    // ========== 금지일 ==========

    List<LeaveForbidden> findForbidden(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 이미 있는 날짜면 0 */
    int insertForbidden(@Param("workDate") LocalDate workDate, @Param("memo") String memo,
                        @Param("createdBy") Long createdBy);

    int deleteForbidden(@Param("workDate") LocalDate workDate);

    // ========== Block ==========

    List<LeaveBlock> findBlocks(@Param("leaveMonth") LocalDate leaveMonth);

    boolean existsBlock(@Param("leaveMonth") LocalDate leaveMonth, @Param("roundNo") int roundNo,
                        @Param("employeeName") String employeeName);

    void deleteBlocks(@Param("leaveMonth") LocalDate leaveMonth);

    void insertBlocks(@Param("leaveMonth") LocalDate leaveMonth, @Param("blocks") List<LeaveBlock> blocks,
                      @Param("createdBy") Long createdBy);

    // ========== 신청 ==========

    /** 기간 안의 신청 전부 (상태 무관) */
    List<LeaveRequest> findRequests(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 한 기사의 기간 안 신청 전부 (상태 무관) */
    List<LeaveRequest> findRequestsOf(@Param("employeeName") String employeeName,
                                      @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** 한 건 (없으면 null) */
    LeaveRequest findRequest(@Param("id") Long id);

    /** 한 건을 잠그고 읽는다 (없으면 null) */
    LeaveRequest lockRequest(@Param("id") Long id);

    boolean existsActiveRequest(@Param("employeeName") String employeeName, @Param("workDate") LocalDate workDate);

    void insertRequest(@Param("employeeName") String employeeName, @Param("workDate") LocalDate workDate,
                       @Param("roundNo") int roundNo, @Param("leaveType") LeaveType leaveType,
                       @Param("baseShift") Shift baseShift,
                       @Param("status") LeaveStatus status, @Param("memo") String memo,
                       @Param("createdBy") Long createdBy, @Param("decidedBy") Long decidedBy);

    void updateStatus(@Param("id") Long id, @Param("status") LeaveStatus status,
                      @Param("decidedBy") Long decidedBy, @Param("memo") String memo);

    void updateStatuses(@Param("ids") Collection<Long> ids, @Param("status") LeaveStatus status,
                        @Param("decidedBy") Long decidedBy);

    /**
     * 아직 위로휴가 메뉴에 기록되지 않은(같은 날짜 사용 기록이 없는) 살아 있는 2차 위로 신청 수.
     * 위로 잔여에서 이만큼을 더 빼야 실제로 쓸 수 있는 개수가 된다.
     */
    int countUnrecordedComfort(@Param("employeeName") String employeeName,
                               @Param("from") LocalDate from, @Param("to") LocalDate to);

    // ========== 직원 이름 변경 ==========

    void renameRequests(@Param("oldName") String oldName, @Param("newName") String newName);

    void renameBlocks(@Param("oldName") String oldName, @Param("newName") String newName);
}

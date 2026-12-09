package com.haedong.erp.domains.leave;

import com.haedong.erp.domains.auth.LoginUser;
import com.haedong.erp.domains.leave.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** 휴무신청 관리 API (관리자 이상: SecurityConfig 에서 /api/leave-admin/** 를 제한) */
@RestController
@RequestMapping("/api/leave-admin")
@RequiredArgsConstructor
public class LeaveAdminController {

    private final LeaveAdminService leaveAdminService;

    @GetMapping
    public LeaveAdminResponse month(@RequestParam int year, @RequestParam int month) {
        return leaveAdminService.month(year, month);
    }

    @PutMapping("/rounds")
    public void saveRounds(@RequestParam int year, @RequestParam int month,
                           @Valid @RequestBody RoundSaveRequest request) {
        leaveAdminService.saveRounds(year, month, request);
    }

    @PostMapping("/rounds/{roundNo}/confirm")
    public ConfirmResult confirm(@RequestParam int year, @RequestParam int month, @PathVariable int roundNo,
                                 @AuthenticationPrincipal LoginUser loginUser) {
        return leaveAdminService.confirm(year, month, roundNo, loginUser);
    }

    @PutMapping("/quotas")
    public void saveQuotas(@RequestParam int year, @RequestParam int month,
                           @Valid @RequestBody QuotaSaveRequest request,
                           @AuthenticationPrincipal LoginUser loginUser) {
        leaveAdminService.saveQuotas(year, month, request, loginUser);
    }

    @PostMapping("/forbidden")
    @ResponseStatus(HttpStatus.CREATED)
    public void addForbidden(@Valid @RequestBody ForbiddenCreateRequest request,
                             @AuthenticationPrincipal LoginUser loginUser) {
        leaveAdminService.addForbidden(request, loginUser);
    }

    @DeleteMapping("/forbidden/{workDate}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteForbidden(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate workDate) {
        leaveAdminService.deleteForbidden(workDate);
    }

    @PutMapping("/blocks")
    public void saveBlocks(@RequestParam int year, @RequestParam int month,
                           @Valid @RequestBody BlockSaveRequest request,
                           @AuthenticationPrincipal LoginUser loginUser) {
        leaveAdminService.saveBlocks(year, month, request, loginUser);
    }

    @PostMapping("/pre-leaves")
    @ResponseStatus(HttpStatus.CREATED)
    public PreLeaveResult createPreLeaves(@RequestParam int year, @RequestParam int month,
                                          @Valid @RequestBody PreLeaveCreateRequest request,
                                          @AuthenticationPrincipal LoginUser loginUser) {
        return leaveAdminService.createPreLeaves(year, month, request, loginUser);
    }

    @PostMapping("/requests/{id}/reject")
    public void reject(@PathVariable Long id, @Valid @RequestBody(required = false) RejectRequest request,
                       @AuthenticationPrincipal LoginUser loginUser) {
        leaveAdminService.reject(id, request, loginUser);
    }
}

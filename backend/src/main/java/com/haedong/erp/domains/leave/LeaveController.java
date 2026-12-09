package com.haedong.erp.domains.leave;

import com.haedong.erp.domains.auth.LoginUser;
import com.haedong.erp.domains.leave.dto.LeaveApplyRequest;
import com.haedong.erp.domains.leave.dto.MyLeaveResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 기사 본인의 휴무 신청 API (로그인한 누구나). 누가 신청하는지는 로그인 정보로만 정한다 —
 * 요청에 기사 이름을 받지 않으므로 다른 사람 이름으로 신청할 수 없다.
 */
@RestController
@RequestMapping("/api/leave")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveService leaveService;

    @GetMapping("/me")
    public MyLeaveResponse my(@RequestParam int year, @RequestParam int month,
                              @AuthenticationPrincipal LoginUser loginUser) {
        return leaveService.my(year, month, loginUser);
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public void apply(@Valid @RequestBody LeaveApplyRequest request, @AuthenticationPrincipal LoginUser loginUser) {
        leaveService.apply(request, loginUser);
    }

    @PostMapping("/requests/{id}/cancel")
    public void cancel(@PathVariable Long id, @AuthenticationPrincipal LoginUser loginUser) {
        leaveService.cancel(id, loginUser);
    }
}

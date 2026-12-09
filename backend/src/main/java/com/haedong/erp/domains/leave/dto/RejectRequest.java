package com.haedong.erp.domains.leave.dto;

import jakarta.validation.constraints.Size;

/** 반려 사유 (선택) */
public record RejectRequest(@Size(max = 200) String memo) {
}

package com.haedong.erp.domains.leave;

import com.haedong.erp.config.SecurityConfig;
import com.haedong.erp.domains.employee.EmployeeMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 휴무신청 API 의 권한·입력 검증 규칙. DB 없이 컨트롤러와 보안 설정만 띄워서 확인한다 */
@WebMvcTest({LeaveController.class, LeaveAdminController.class})
@Import(SecurityConfig.class)
class LeaveControllerSecurityTest {

    private static final String QUERY = "?year=2026&month=12";

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    LeaveService leaveService;

    @MockitoBean
    LeaveAdminService leaveAdminService;

    @MockitoBean
    UserDetailsService userDetailsService;

    // SecurityConfig 의 AuthStateCheckFilter 가 사용
    @MockitoBean
    EmployeeMapper employeeMapper;

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/leave/me" + QUERY)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/leave-admin" + QUERY)).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void 일반_사용자는_본인_신청은_되고_관리는_403() throws Exception {
        mockMvc.perform(get("/api/leave/me" + QUERY)).andExpect(status().isOk());
        mockMvc.perform(post("/api/leave/requests").with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("{\"workDate\": \"2026-12-03\", \"leaveType\": \"SELECT\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/leave/requests/1/cancel").with(csrf())).andExpect(status().isOk());

        mockMvc.perform(get("/api/leave-admin" + QUERY)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/leave-admin/rounds/1/confirm" + QUERY).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/leave-admin/quotas" + QUERY).with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("{\"items\": [{\"workDate\": \"2026-12-03\", \"quota\": 3}]}"))
                .andExpect(status().isForbidden());

        then(leaveAdminService).should(never()).confirm(anyInt(), anyInt(), anyInt(), any());
        then(leaveAdminService).should(never()).saveQuotas(anyInt(), anyInt(), any(), any());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 관리자는_월_현황을_보고_TO를_저장한다() throws Exception {
        mockMvc.perform(get("/api/leave-admin" + QUERY)).andExpect(status().isOk());
        mockMvc.perform(put("/api/leave-admin/quotas" + QUERY).with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("{\"items\": [{\"workDate\": \"2026-12-03\", \"quota\": 3}]}"))
                .andExpect(status().isOk());

        then(leaveAdminService).should().month(2026, 12);
        then(leaveAdminService).should().saveQuotas(anyInt(), anyInt(), any(), any());
    }

    @Test
    @WithMockUser(roles = "MASTER")
    void 최고_관리자는_차수를_확정하고_반려한다() throws Exception {
        mockMvc.perform(post("/api/leave-admin/rounds/1/confirm" + QUERY).with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/leave-admin/requests/7/reject").with(csrf())).andExpect(status().isOk());

        then(leaveAdminService).should().confirm(2026, 12, 1, null);
        then(leaveAdminService).should().reject(7L, null, null);
    }

    @Test
    @WithMockUser(roles = "USER")
    void 신청_종류가_없으면_400() throws Exception {
        mockMvc.perform(post("/api/leave/requests").with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("{\"workDate\": \"2026-12-03\"}"))
                .andExpect(status().isBadRequest());

        then(leaveService).should(never()).apply(any(), any());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 차수_번호가_범위를_벗어나면_400() throws Exception {
        mockMvc.perform(put("/api/leave-admin/rounds" + QUERY).with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("{\"rounds\": [{\"roundNo\": 4, \"openAt\": \"2026-11-20T09:00:00\","
                                + " \"closeAt\": \"2026-11-22T18:00:00\"}]}"))
                .andExpect(status().isBadRequest());

        then(leaveAdminService).should(never()).saveRounds(anyInt(), anyInt(), any());
    }
}

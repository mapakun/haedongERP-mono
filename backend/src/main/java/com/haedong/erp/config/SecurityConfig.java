package com.haedong.erp.config;

import com.haedong.erp.domains.auth.AuthStateCheckFilter;
import com.haedong.erp.domains.employee.EmployeeMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, EmployeeMapper employeeMapper)
            throws Exception {
        http
                .csrf(csrf -> csrf.spa())
                .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
                // 권한 검사 직전에, 로그인 이후 계정 정보가 바뀌었는지 확인
                .addFilterBefore(new AuthStateCheckFilter(employeeMapper), AuthorizationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/api/auth/csrf", "/error").permitAll()
                        // 직원: 목록은 로그인한 누구나 (일반 사용자는 이름·직종·서열만), 나머지는 관리자 이상
                        .requestMatchers(HttpMethod.GET, "/api/employees/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/employees/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/employees/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/employees/**").hasRole("ADMIN")
                        // 노선: 목록은 로그인한 누구나, 등록·수정·삭제는 관리자 이상
                        .requestMatchers(HttpMethod.POST, "/api/routes/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/routes/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/routes/**").hasRole("ADMIN")
                        // 차량: 목록은 로그인한 누구나, 등록·배정 변경·삭제는 관리자 이상
                        .requestMatchers(HttpMethod.POST, "/api/vehicles/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/vehicles/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/vehicles/**").hasRole("ADMIN")
                        // 시간표·장소 이름: 조회는 로그인한 누구나, 추가·수정·삭제·복사는 관리자 이상
                        .requestMatchers(HttpMethod.POST, "/api/timetables/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/timetables/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/timetables/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/route-points/**").hasRole("ADMIN")
                        // 위로휴가: 조회는 로그인한 누구나, 사용 기록·대상자·계약 변경은 관리자 이상
                        .requestMatchers(HttpMethod.POST, "/api/comfort-leave/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/comfort-leave/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/comfort-leave/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/missed-trips/stats").hasRole("ADMIN")
                        // 결행: 목록 조회는 로그인한 누구나, 입력·수정·삭제와 엑셀 내보내기는 관리자 이상
                        .requestMatchers(HttpMethod.GET, "/api/missed-trips/export").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/missed-trips/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/missed-trips/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/missed-trips/**").hasRole("ADMIN")
                        // 근무표: 지금은 관리자 이상만 (기사 본인 조회는 3단계에서 따로 연다)
                        .requestMatchers("/api/duty/**").hasRole("ADMIN")
                        // 노선 근무표: 근무표 데이터를 보여주므로 같은 기준(관리자 이상)
                        .requestMatchers("/api/route-rosters/**").hasRole("ADMIN")
                        // 단축·심야: 조회는 로그인한 누구나, 저장은 관리자 이상
                        .requestMatchers(HttpMethod.PUT, "/api/special-duty/**").hasRole("ADMIN")
                        // 공휴일: 조회는 로그인한 누구나, 등록·삭제는 관리자 이상
                        .requestMatchers(HttpMethod.POST, "/api/holidays/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/holidays/**").hasRole("ADMIN")
                        // 휴무신청 관리는 관리자 이상. 기사 본인 신청(/api/leave/**)은 로그인한 누구나
                        .requestMatchers("/api/leave-admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                )
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler())
                );

        return http.build();
    }

    /** 권한 계층: MASTER 는 ADMIN 의 모든 권한을, ADMIN 은 USER 의 모든 권한을 가진다 */
    @Bean
    public RoleHierarchy roleHierarchy() {
        return RoleHierarchyImpl.withDefaultRolePrefix()
                .role("MASTER").implies("ADMIN")
                .role("ADMIN").implies("USER")
                .build();
    }

    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
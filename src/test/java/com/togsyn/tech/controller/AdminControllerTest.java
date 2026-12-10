package com.togsyn.tech.controller;

import com.togsyn.tech.dto.AdminWalletBalanceDTO;
import com.togsyn.tech.dto.AdminWalletTransactionDTO;
import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.entity.Role;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.UserRole;
import com.togsyn.tech.exception.GlobalExceptionHandler;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.service.UserQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminControllerTest {

    private static final String ADMIN_USER_ID = "admin-keycloak-id";
    private static final String NON_ADMIN_USER_ID = "regular-keycloak-id";

    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private WalletRepository walletRepository;
    @Mock private WalletTransactionRepository walletTransactionRepository;
    @Mock private ContactUnlockRepository contactUnlockRepository;
    @Mock private JobRepository jobRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private UserQueryService userQueryService;
    @Mock private Jwt mockJwt;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AdminController controller = new AdminController(userDetailsRepository, walletRepository,
                walletTransactionRepository, contactUnlockRepository, jobRepository, jobApplicationRepository, userQueryService);
        HandlerMethodArgumentResolver jwtResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().equals(Jwt.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer, NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                return mockJwt;
            }
        };
        mockMvc = MockMvcBuilders.standaloneSetup(controller).setCustomArgumentResolvers(jwtResolver)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    private UserDetails adminCaller() {
        UserDetails admin = new UserDetails();
        admin.setId(1L);
        return admin;
    }

    private UserDetails nonAdminCaller() {
        UserDetails user = new UserDetails();
        user.setId(2L);
        return user;
    }

    @Test
    void getStats_AdminCaller_ReturnsAggregatedStats() throws Exception {
        when(mockJwt.getSubject()).thenReturn(ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(ADMIN_USER_ID)).thenReturn(adminCaller());
        when(userDetailsRepository.isAdmin(1L)).thenReturn(true);
        when(userDetailsRepository.countByDeletedFalse()).thenReturn(100L);
        when(userDetailsRepository.countByRoleCode("role_teacher")).thenReturn(10L);
        when(userDetailsRepository.countByRoleCode("role_student")).thenReturn(20L);
        when(userDetailsRepository.countByRoleCode("role_job_seeker")).thenReturn(30L);
        when(userDetailsRepository.countByRoleCode("role_recruiter")).thenReturn(5L);
        when(userDetailsRepository.countByRoleCode("role_aspirant")).thenReturn(12L);
        when(userDetailsRepository.countByRoleCode("role_k12_student")).thenReturn(8L);
        when(walletRepository.sumAllBalances()).thenReturn(new BigDecimal("12345.67"));
        when(walletTransactionRepository.sumAmountByStatusAndTypes(eq("SUCCESS"), eq(List.of("CONTACT_UNLOCK", "DEBIT"))))
                .thenReturn(new BigDecimal("999.00"));
        when(walletTransactionRepository.sumAmountByStatusAndTypes(eq("SUCCESS"), eq(List.of("RECHARGE"))))
                .thenReturn(new BigDecimal("1500.00"));
        when(contactUnlockRepository.count()).thenReturn(7L);
        // Called twice with different cutoffs (today, then last-5-min) --
        // Mockito returns these in call order since both calls match the
        // same any()-matched stub.
        when(userDetailsRepository.countByLastSeenAtAfter(any())).thenReturn(3L, 1L);
        when(jobRepository.count()).thenReturn(50L);
        when(jobApplicationRepository.count()).thenReturn(80L);

        mockMvc.perform(get("/admin/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(100))
                .andExpect(jsonPath("$.totalTeachers").value(10))
                .andExpect(jsonPath("$.totalStudents").value(20))
                .andExpect(jsonPath("$.totalJobSeekers").value(30))
                .andExpect(jsonPath("$.totalRecruiters").value(5))
                .andExpect(jsonPath("$.totalAspirants").value(12))
                .andExpect(jsonPath("$.totalK12Students").value(8))
                .andExpect(jsonPath("$.totalWalletBalance").value(12345.67))
                .andExpect(jsonPath("$.totalRevenue").value(999.00))
                .andExpect(jsonPath("$.totalContactUnlocks").value(7))
                .andExpect(jsonPath("$.totalJobs").value(50))
                .andExpect(jsonPath("$.totalApplications").value(80))
                .andExpect(jsonPath("$.activeUsersToday").value(3))
                .andExpect(jsonPath("$.currentlyOnline").value(1))
                .andExpect(jsonPath("$.totalRecharged").value(1500.00));
    }

    @Test
    void getWalletTransactions_AdminCaller_ReturnsTransactions() throws Exception {
        when(mockJwt.getSubject()).thenReturn(ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(ADMIN_USER_ID)).thenReturn(adminCaller());
        when(userDetailsRepository.isAdmin(1L)).thenReturn(true);

        AdminWalletTransactionDTO txn = new AdminWalletTransactionDTO(
                1L, "target-user-id", "Jane", "Doe", "jane@example.com",
                "RECHARGE", new BigDecimal("500.00"), "INR", java.time.LocalDateTime.now());
        when(walletTransactionRepository.findAllWithOwnerByStatus("SUCCESS")).thenReturn(List.of(txn));

        mockMvc.perform(get("/admin/wallet-transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value("target-user-id"))
                .andExpect(jsonPath("$[0].txnType").value("RECHARGE"))
                .andExpect(jsonPath("$[0].amount").value(500.00));
    }

    @Test
    void getWalletTransactions_NonAdminCaller_Returns403() throws Exception {
        when(mockJwt.getSubject()).thenReturn(NON_ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(NON_ADMIN_USER_ID)).thenReturn(nonAdminCaller());
        when(userDetailsRepository.isAdmin(2L)).thenReturn(false);

        mockMvc.perform(get("/admin/wallet-transactions")).andExpect(status().isForbidden());
    }

    @Test
    void getWalletBalances_AdminCaller_ReturnsCurrentBalances() throws Exception {
        when(mockJwt.getSubject()).thenReturn(ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(ADMIN_USER_ID)).thenReturn(adminCaller());
        when(userDetailsRepository.isAdmin(1L)).thenReturn(true);

        AdminWalletBalanceDTO balance = new AdminWalletBalanceDTO(
                "target-user-id", "Jane", "Doe", "jane@example.com", new BigDecimal("50.00"), "INR");
        when(walletRepository.findAllNonZeroBalancesWithOwner()).thenReturn(List.of(balance));

        mockMvc.perform(get("/admin/wallet-balances"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value("target-user-id"))
                .andExpect(jsonPath("$[0].balance").value(50.00));
    }

    @Test
    void getWalletBalances_NonAdminCaller_Returns403() throws Exception {
        when(mockJwt.getSubject()).thenReturn(NON_ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(NON_ADMIN_USER_ID)).thenReturn(nonAdminCaller());
        when(userDetailsRepository.isAdmin(2L)).thenReturn(false);

        mockMvc.perform(get("/admin/wallet-balances")).andExpect(status().isForbidden());
    }

    @Test
    void getStats_NonAdminCaller_Returns403() throws Exception {
        when(mockJwt.getSubject()).thenReturn(NON_ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(NON_ADMIN_USER_ID)).thenReturn(nonAdminCaller());
        when(userDetailsRepository.isAdmin(2L)).thenReturn(false);

        mockMvc.perform(get("/admin/stats")).andExpect(status().isForbidden());
    }

    @Test
    void getStats_UnknownCaller_Returns403() throws Exception {
        when(mockJwt.getSubject()).thenReturn("ghost-user-id");
        when(userDetailsRepository.findByUserId("ghost-user-id")).thenReturn(null);

        mockMvc.perform(get("/admin/stats")).andExpect(status().isForbidden());
    }

    @Test
    void getUserDetails_AdminCaller_ReturnsTargetUser() throws Exception {
        when(mockJwt.getSubject()).thenReturn(ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(ADMIN_USER_ID)).thenReturn(adminCaller());
        when(userDetailsRepository.isAdmin(1L)).thenReturn(true);
        UserDetailsDTO target = new UserDetailsDTO();
        target.setUserId("target-user-id");
        target.setFirstName("Jane");
        when(userQueryService.getUserByUserId("target-user-id")).thenReturn(target);

        mockMvc.perform(get("/admin/users/target-user-id"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Jane"));
    }

    @Test
    void getUserDetails_NonAdminCaller_Returns403() throws Exception {
        when(mockJwt.getSubject()).thenReturn(NON_ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(NON_ADMIN_USER_ID)).thenReturn(nonAdminCaller());
        when(userDetailsRepository.isAdmin(2L)).thenReturn(false);

        mockMvc.perform(get("/admin/users/target-user-id")).andExpect(status().isForbidden());
    }

    private UserDetails realUserWithRole(String userId, String firstName, String roleCode) {
        UserDetails user = new UserDetails();
        user.setUserId(userId);
        user.setFirstName(firstName);
        user.setLastName("Lastname");
        user.setEmail(userId + "@example.com");
        user.setActive(true);
        Role role = new Role();
        role.setRoleCode(roleCode);
        UserRole userRole = new UserRole();
        userRole.setRole(role);
        user.setUserRoles(List.of(userRole));
        return user;
    }

    @SuppressWarnings("unchecked")
    @Test
    void listUsers_AdminCaller_ReturnsRealPaginatedUsers() throws Exception {
        when(mockJwt.getSubject()).thenReturn(ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(ADMIN_USER_ID)).thenReturn(adminCaller());
        when(userDetailsRepository.isAdmin(1L)).thenReturn(true);

        UserDetails teacher = realUserWithRole("teacher-1", "Priya", "role_teacher");
        when(userDetailsRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(teacher), org.springframework.data.domain.PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/admin/users").param("role", "role_teacher"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].userId").value("teacher-1"))
                .andExpect(jsonPath("$.content[0].firstName").value("Priya"))
                .andExpect(jsonPath("$.content[0].roles[0]").value("role_teacher"))
                .andExpect(jsonPath("$.content[0].active").value(true));
    }

    @Test
    void listUsers_NonAdminCaller_Returns403() throws Exception {
        when(mockJwt.getSubject()).thenReturn(NON_ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(NON_ADMIN_USER_ID)).thenReturn(nonAdminCaller());
        when(userDetailsRepository.isAdmin(2L)).thenReturn(false);

        mockMvc.perform(get("/admin/users")).andExpect(status().isForbidden());
    }

    @Test
    void setUserActive_AdminCaller_DeactivatesRealUser() throws Exception {
        when(mockJwt.getSubject()).thenReturn(ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(ADMIN_USER_ID)).thenReturn(adminCaller());
        when(userDetailsRepository.isAdmin(1L)).thenReturn(true);
        UserDetails target = realUserWithRole("target-user-id", "Jane", "role_student");
        when(userDetailsRepository.findByUserId("target-user-id")).thenReturn(target);

        mockMvc.perform(put("/admin/users/target-user-id/active").param("active", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("target-user-id"))
                .andExpect(jsonPath("$.active").value(false));

        assert !target.getActive();
        verify(userDetailsRepository).save(target);
    }

    @Test
    void setUserActive_UnknownTarget_Returns404() throws Exception {
        when(mockJwt.getSubject()).thenReturn(ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(ADMIN_USER_ID)).thenReturn(adminCaller());
        when(userDetailsRepository.isAdmin(1L)).thenReturn(true);
        when(userDetailsRepository.findByUserId("ghost")).thenReturn(null);

        mockMvc.perform(put("/admin/users/ghost/active").param("active", "true"))
                .andExpect(status().isNotFound());
    }

    @Test
    void setUserActive_NonAdminCaller_Returns403() throws Exception {
        when(mockJwt.getSubject()).thenReturn(NON_ADMIN_USER_ID);
        when(userDetailsRepository.findByUserId(NON_ADMIN_USER_ID)).thenReturn(nonAdminCaller());
        when(userDetailsRepository.isAdmin(2L)).thenReturn(false);

        mockMvc.perform(put("/admin/users/target-user-id/active").param("active", "false"))
                .andExpect(status().isForbidden());
    }
}

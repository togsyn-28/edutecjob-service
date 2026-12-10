package com.togsyn.tech.controller;

import com.togsyn.tech.dto.AdminStatsDTO;
import com.togsyn.tech.dto.AdminUserSummaryDTO;
import com.togsyn.tech.dto.AdminWalletBalanceDTO;
import com.togsyn.tech.dto.AdminWalletTransactionDTO;
import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.entity.TransactionType;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.service.UserQueryService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
public class AdminController {

    // Every wallet debit that counts as platform revenue -- profile views
    // and contact unlocks are both recorded as CONTACT_UNLOCK, direct
    // wallet payments as DEBIT. Shared with the Total Revenue KPI below so
    // that number and the wallet-transactions drill-down's "Total Deducted"
    // always describe the same population (same reasoning as the role-code
    // stats cards above).
    private static final List<String> REVENUE_TXN_TYPES = List.of(
            TransactionType.CONTACT_UNLOCK.name(), TransactionType.DEBIT.name());
    private static final String TXN_STATUS_SUCCESS = "SUCCESS";

    private final UserDetailsRepository userDetailsRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final ContactUnlockRepository contactUnlockRepository;
    private final JobRepository jobRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserQueryService userQueryService;

    public AdminController(UserDetailsRepository userDetailsRepository,
                            WalletRepository walletRepository,
                            WalletTransactionRepository walletTransactionRepository,
                            ContactUnlockRepository contactUnlockRepository,
                            JobRepository jobRepository,
                            JobApplicationRepository jobApplicationRepository,
                            UserQueryService userQueryService) {
        this.userDetailsRepository = userDetailsRepository;
        this.walletRepository = walletRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.contactUnlockRepository = contactUnlockRepository;
        this.jobRepository = jobRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.userQueryService = userQueryService;
    }

    // Re-derives admin status from the DB (not the JWT's own role claims)
    // on every call -- same isAdmin() method/pattern QuizService already
    // relies on for GD practice access, source of truth over trusting the
    // token's embedded roles.
    private void requireAdmin(Jwt jwt) {
        UserDetails caller = jwt == null ? null : userDetailsRepository.findByUserId(jwt.getSubject());
        if (caller == null || !userDetailsRepository.isAdmin(caller.getId())) {
            throw new UnauthorizedAccessException("Admin role required");
        }
    }

    @GetMapping("/stats")
    public ResponseEntity<AdminStatsDTO> getStats(@AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);

        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();

        // Every card here counts by role_code, not by dedicated profile-table
        // row count -- the "click to view" list below it also filters by
        // role_code (AdminController.listUsers()), so the number shown must
        // measure the same population the click-through opens. A user can
        // hold a role (e.g. role_student) without ever having filled in that
        // role's profile-detail table, which is why the two used to disagree
        // (3 profile rows vs ~8 role assignments for the same "Trainees"
        // card) -- not multiple roles, a metric-definition mismatch.
        AdminStatsDTO stats = new AdminStatsDTO(
                userDetailsRepository.countByDeletedFalse(),
                userDetailsRepository.countByRoleCode("role_teacher"),
                userDetailsRepository.countByRoleCode("role_student"),
                userDetailsRepository.countByRoleCode("role_job_seeker"),
                userDetailsRepository.countByRoleCode("role_recruiter"),
                userDetailsRepository.countByRoleCode("role_aspirant"),
                userDetailsRepository.countByRoleCode("role_k12_student"),
                walletRepository.sumAllBalances(),
                walletTransactionRepository.sumAmountByStatusAndTypes(TXN_STATUS_SUCCESS, REVENUE_TXN_TYPES),
                walletTransactionRepository.sumAmountByStatusAndTypes(TXN_STATUS_SUCCESS, List.of(TransactionType.RECHARGE.name())),
                contactUnlockRepository.count(),
                userDetailsRepository.countByLastSeenAtAfter(startOfToday),
                jobRepository.count(),
                jobApplicationRepository.count(),
                userDetailsRepository.countByLastSeenAtAfter(LocalDateTime.now().minusMinutes(5))
        );

        return ResponseEntity.ok(stats);
    }

    // Every successful recharge and deduction, newest first, with the
    // wallet owner's name/email -- backs the Wallet Recharges ("who
    // recharged") and Total Revenue ("per-user recharged vs deducted")
    // drill-down panels on the admin dashboard.
    @GetMapping("/wallet-transactions")
    public ResponseEntity<List<AdminWalletTransactionDTO>> getWalletTransactions(@AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return ResponseEntity.ok(walletTransactionRepository.findAllWithOwnerByStatus(TXN_STATUS_SUCCESS));
    }

    // Every user's CURRENT (unspent) wallet balance -- distinct from the
    // transaction history above. This is what the Wallet Balance KPI
    // actually means (money sitting unspent right now), so its drill-down
    // must show this, not the all-time recharge history, which sums to a
    // different, larger number (recharged money that's since been spent).
    @GetMapping("/wallet-balances")
    public ResponseEntity<List<AdminWalletBalanceDTO>> getWalletBalances(@AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return ResponseEntity.ok(walletRepository.findAllNonZeroBalancesWithOwner());
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<UserDetailsDTO> getUserDetails(@PathVariable String userId, @AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);
        return ResponseEntity.ok(userQueryService.getUserByUserId(userId));
    }

    // role="ALL" (default) lists every non-deleted user; any other value
    // must be a real role_code (role_teacher/role_student/role_job_seeker/
    // role_recruiter/role_admin) -- matches side-menu.ts's own role-flag
    // naming so the frontend can pass the same strings it already uses.
    @GetMapping("/users")
    public ResponseEntity<Page<AdminUserSummaryDTO>> listUsers(
            @RequestParam(defaultValue = "ALL") String role,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);

        Specification<UserDetails> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.or(cb.isNull(root.get("deleted")), cb.isFalse(root.get("deleted"))));

            if (!"ALL".equalsIgnoreCase(role)) {
                predicates.add(cb.equal(cb.lower(root.join("userRoles").join("role").get("roleCode")), role.toLowerCase()));
            }

            if (search != null && !search.isBlank()) {
                String like = "%" + search.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("firstName")), like),
                        cb.like(cb.lower(root.get("lastName")), like),
                        cb.like(cb.lower(root.get("email")), like)
                ));
            }

            query.distinct(true);
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size);
        Page<UserDetails> users = userDetailsRepository.findAll(spec, pageable);
        Page<AdminUserSummaryDTO> dtoPage = users.map(this::toSummaryDTO);
        return ResponseEntity.ok(dtoPage);
    }

    private AdminUserSummaryDTO toSummaryDTO(UserDetails user) {
        List<String> roles = user.getUserRoles().stream()
                .map(ur -> ur.getRole().getRoleCode())
                .toList();
        return new AdminUserSummaryDTO(
                user.getUserId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                roles,
                user.getActive(),
                user.getCreatedDate()
        );
    }

    // Soft deactivate/reactivate only -- never a hard delete. Reversible,
    // and preserves every historical record (attempts, applications,
    // payments) tied to this account.
    @PutMapping("/users/{userId}/active")
    public ResponseEntity<Map<String, Object>> setUserActive(
            @PathVariable String userId,
            @RequestParam boolean active,
            @AuthenticationPrincipal Jwt jwt) {
        requireAdmin(jwt);

        UserDetails target = userDetailsRepository.findByUserId(userId);
        if (target == null || Boolean.TRUE.equals(target.getDeleted())) {
            throw new UserNotFoundException("User not found");
        }

        target.setActive(active);
        userDetailsRepository.save(target);

        return ResponseEntity.ok(Map.of("userId", userId, "active", active));
    }
}

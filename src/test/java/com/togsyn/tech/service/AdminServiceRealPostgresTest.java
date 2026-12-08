package com.togsyn.tech.service;

import com.togsyn.tech.dto.AdminDashboardDTO;
import com.togsyn.tech.dto.AdminWalletTransactionDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Runs the admin dashboard's JPQL/native queries (stats counts, wallet totals,
 * wallet-transaction drill-down, admin check) against a REAL PostgreSQL, since
 * those queries are only validated by Hibernate at startup, not at compile time.
 */
@DataJpaTest
@Import(AdminService.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DirtiesContext
class AdminServiceRealPostgresTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:18");

    @org.springframework.test.context.DynamicPropertySource
    static void props(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    static final AtomicLong NEXT_ROLE_ID = new AtomicLong(1);

    @Autowired UserDetailsRepository users;
    @Autowired RoleRepository roles;
    @Autowired UserRoleRepository userRoles;
    @Autowired WalletRepository wallets;
    @Autowired WalletTransactionRepository transactions;
    @Autowired AdminService adminService;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    UserDetails trainer;
    UserDetails recruiter;
    UserDetails admin;
    UserDetails deletedTrainer;

    @BeforeEach
    void setup() {
        jdbc.execute("TRUNCATE wallet_transactions, wallet, user_role, roles, user_details CASCADE");

        Role teacherRole = roles.save(role(Constants.ROLE_CODE_TEACHER));
        Role recruiterRole = roles.save(role(Constants.ROLE_CODE_RECRUITER));
        Role adminRole = roles.save(role(Constants.ROLE_CODE_ADMIN));

        trainer = users.save(user("trainer-1", "Asha", "Rao", true, false));
        recruiter = users.save(user("recruiter-1", "Ravi", "Kumar", true, false));
        admin = users.save(user("admin-1", "Site", "Admin", true, false));
        deletedTrainer = users.save(user("trainer-deleted", "Old", "Account", true, true));

        link(trainer, teacherRole);
        link(deletedTrainer, teacherRole);
        link(recruiter, recruiterRole);
        link(admin, adminRole);

        Wallet trainerWallet = wallets.save(wallet(trainer, "40.00"));
        Wallet recruiterWallet = wallets.save(wallet(recruiter, "60.00"));

        txn(trainerWallet, "100.00", TransactionType.RECHARGE, Constants.TXN_STATUS_SUCCESS);
        txn(trainerWallet, "30.00", TransactionType.CONTACT_UNLOCK, Constants.TXN_STATUS_SUCCESS);
        txn(trainerWallet, "30.00", TransactionType.DEBIT, Constants.TXN_STATUS_SUCCESS);
        txn(recruiterWallet, "100.00", TransactionType.RECHARGE, Constants.TXN_STATUS_SUCCESS);
        txn(recruiterWallet, "40.00", TransactionType.CONTACT_UNLOCK, Constants.TXN_STATUS_SUCCESS);
        // Neither of these may count as revenue or appear in the drill-down:
        txn(recruiterWallet, "500.00", TransactionType.CONTACT_UNLOCK, "FAILED");
        txn(recruiterWallet, "10.00", TransactionType.REFUND, Constants.TXN_STATUS_SUCCESS);
    }

    @Test
    void statsCountActiveUsersByRoleCodeAndSumWalletsAndRevenue() {
        AdminDashboardDTO stats = adminService.getDashboardStats();

        assertThat(stats.getTotalUsers()).isEqualTo(3L);          // deleted account excluded
        assertThat(stats.getTotalTeachers()).isEqualTo(1L);       // deleted trainer excluded
        assertThat(stats.getTotalRecruiters()).isEqualTo(1L);
        assertThat(stats.getTotalStudents()).isZero();
        assertThat(stats.getTotalJobSeekers()).isZero();
        assertThat(stats.getTotalWalletBalance()).isEqualByComparingTo("100.00");
        // 30 + 30 + 40 successful deductions; recharges, refunds and failed rows excluded
        assertThat(stats.getTotalRevenue()).isEqualByComparingTo("100.00");
    }

    @Test
    void walletTransactionsCarryOwnerAndExcludeFailedRows() {
        List<AdminWalletTransactionDTO> rows = adminService.getWalletTransactions();

        assertThat(rows)
                .extracting(AdminWalletTransactionDTO::getUserId,
                        AdminWalletTransactionDTO::getFirstName,
                        AdminWalletTransactionDTO::getEmail,
                        AdminWalletTransactionDTO::getTxnType,
                        r -> r.getAmount().stripTrailingZeros().toPlainString(),
                        AdminWalletTransactionDTO::getCurrencyCode)
                .containsExactlyInAnyOrder(
                        tuple("trainer-1", "Asha", "trainer-1@example.test", "RECHARGE", "100", "INR"),
                        tuple("trainer-1", "Asha", "trainer-1@example.test", "CONTACT_UNLOCK", "30", "INR"),
                        tuple("trainer-1", "Asha", "trainer-1@example.test", "DEBIT", "30", "INR"),
                        tuple("recruiter-1", "Ravi", "recruiter-1@example.test", "RECHARGE", "100", "INR"),
                        tuple("recruiter-1", "Ravi", "recruiter-1@example.test", "CONTACT_UNLOCK", "40", "INR"),
                        tuple("recruiter-1", "Ravi", "recruiter-1@example.test", "REFUND", "10", "INR"));

        assertThat(rows).extracting(AdminWalletTransactionDTO::getCreatedAt)
                .isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @Test
    void onlyActiveRoleAdminAccountsAreAdmins() {
        assertThat(adminService.isAdmin("admin-1")).isTrue();
        assertThat(adminService.isAdmin("trainer-1")).isFalse();
        assertThat(adminService.isAdmin("no-such-user")).isFalse();
        assertThat(adminService.isAdmin(null)).isFalse();
        assertThat(adminService.isAdmin(" ")).isFalse();

        admin.setActive(false);
        users.save(admin);
        assertThat(adminService.isAdmin("admin-1")).isFalse();
    }

    Role role(String code) {
        Role r = new Role();
        r.setRoleId(NEXT_ROLE_ID.getAndIncrement());
        r.setRoleCode(code);
        r.setRoleName(code);
        return r;
    }

    UserDetails user(String userId, String first, String last, boolean active, boolean deleted) {
        UserDetails u = new UserDetails();
        u.setUserId(userId);
        u.setFirstName(first);
        u.setLastName(last);
        u.setEmail(userId + "@example.test");
        u.setActive(active);
        u.setDeleted(deleted);
        return u;
    }

    void link(UserDetails user, Role role) {
        UserRole link = new UserRole();
        link.setUserDetails(user);
        link.setRole(role);
        userRoles.save(link);
    }

    Wallet wallet(UserDetails owner, String balance) {
        Wallet w = new Wallet();
        w.setUserDetails(owner);
        w.setBalance(new BigDecimal(balance));
        w.setCurrencyCode("INR");
        return w;
    }

    void txn(Wallet wallet, String amount, TransactionType type, String status) {
        transactions.save(WalletTransaction.builder()
                .walletId(wallet.getWalletId())
                .amount(new BigDecimal(amount))
                .currencyCode(wallet.getCurrencyCode())
                .txnType(type.name())
                .status(status)
                .build());
    }
}

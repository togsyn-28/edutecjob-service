package com.togsyn.tech.service;

import com.togsyn.tech.dto.AdminDashboardDTO;
import com.togsyn.tech.dto.AdminWalletTransactionDTO;
import com.togsyn.tech.entity.TransactionType;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.repo.WalletRepository;
import com.togsyn.tech.repo.WalletTransactionRepository;
import com.togsyn.tech.utility.Constants;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminService {

    // Every wallet debit is platform revenue: profile views and contact unlocks
    // are both recorded as CONTACT_UNLOCK, direct wallet payments as DEBIT.
    private static final List<String> REVENUE_TXN_TYPES = List.of(
            TransactionType.CONTACT_UNLOCK.name(),
            TransactionType.DEBIT.name()
    );

    private final UserDetailsRepository userDetailsRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;

    public AdminDashboardDTO getDashboardStats() {

        AdminDashboardDTO dto = new AdminDashboardDTO();

        dto.setTotalUsers(userDetailsRepository.countActiveUsers());

        dto.setTotalTeachers(
                userDetailsRepository.countActiveUsersByRoleCode(Constants.ROLE_CODE_TEACHER));

        dto.setTotalStudents(
                userDetailsRepository.countActiveUsersByRoleCode(Constants.ROLE_CODE_STUDENT));

        dto.setTotalJobSeekers(
                userDetailsRepository.countActiveUsersByRoleCode(Constants.ROLE_CODE_JOB_SEEKER));

        dto.setTotalRecruiters(
                userDetailsRepository.countActiveUsersByRoleCode(Constants.ROLE_CODE_RECRUITER));

        dto.setTotalWalletBalance(walletRepository.sumAllBalances());

        dto.setTotalRevenue(
                walletTransactionRepository.sumAmountByStatusAndTypes(
                        Constants.TXN_STATUS_SUCCESS,
                        REVENUE_TXN_TYPES));

        return dto;
    }

    /** All successful recharges and deductions, newest first, with the wallet owner. */
    public List<AdminWalletTransactionDTO> getWalletTransactions() {

        return walletTransactionRepository.findAllWithOwnerByStatus(
                Constants.TXN_STATUS_SUCCESS);
    }

    /** True only for an active, non-deleted account holding role_admin. */
    public boolean isAdmin(String keycloakUserId) {

        if (keycloakUserId == null || keycloakUserId.isBlank()) {
            return false;
        }

        UserDetails user = userDetailsRepository.findByUserId(keycloakUserId);

        return user != null
                && !Boolean.FALSE.equals(user.getActive())
                && !Boolean.TRUE.equals(user.getDeleted())
                && userDetailsRepository.isAdmin(user.getId());
    }

}

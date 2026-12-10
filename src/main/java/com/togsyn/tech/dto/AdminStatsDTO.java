package com.togsyn.tech.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class AdminStatsDTO {
    private long totalUsers;
    private long totalTeachers;
    private long totalStudents;
    private long totalJobSeekers;
    private long totalRecruiters;
    private long totalAspirants;
    private long totalK12Students;
    private BigDecimal totalWalletBalance;
    private BigDecimal totalRevenue;
    // Money ever recharged into wallets (not yet spent + already spent) --
    // a distinct figure from totalRevenue, which is only money actually
    // consumed for a paid feature. See WalletTransactionRepository.
    private BigDecimal totalRecharged;
    private long totalContactUnlocks;
    // Distinct users with an authenticated request (see
    // UserDetails.lastSeenAt / LastSeenTrackingFilter) since midnight.
    private long activeUsersToday;
    private long totalJobs;
    private long totalApplications;
    // Distinct users with an authenticated request in the last 5 minutes.
    private long currentlyOnline;
}

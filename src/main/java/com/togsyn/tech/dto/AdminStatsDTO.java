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
    private long totalContactUnlocks;
    // Proxy for "active today": no login/last-seen tracking exists in this
    // schema today, so this counts accounts whose row was last updated
    // (including by the user's own activity, e.g. profile/job actions)
    // since midnight -- an undercount of pure read-only visits, not a true
    // last-login metric.
    private long activeUsersToday;
    private long totalJobs;
    private long totalApplications;
}

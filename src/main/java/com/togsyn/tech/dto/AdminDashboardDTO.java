package com.togsyn.tech.dto;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class AdminDashboardDTO {

    private Long totalUsers;

    private Long totalTeachers;

    private Long totalStudents;

    private Long totalJobSeekers;

    private Long totalRecruiters;

    private BigDecimal totalWalletBalance;

    private BigDecimal totalRevenue;

    private Long totalContactUnlocks;

    private Long totalJobs;

    private Long totalApplications;

    private Long activeUsersToday;
}
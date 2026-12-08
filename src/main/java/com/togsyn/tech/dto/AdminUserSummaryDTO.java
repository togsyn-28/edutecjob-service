package com.togsyn.tech.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
public class AdminUserSummaryDTO {
    private String userId;
    private String firstName;
    private String lastName;
    private String email;
    private List<String> roles;
    private Boolean active;
    private LocalDateTime createdDate;
}

package com.togsyn.tech.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ProfileViewerDTO {

    private String userId;

    private String name;

    private String email;

    private String role;

    private BigDecimal budget;

    private LocalDateTime viewedAt;
}

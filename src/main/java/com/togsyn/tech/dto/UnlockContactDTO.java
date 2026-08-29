package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UnlockContactDTO {

    private String recruiterUserId;
    @NotBlank(message = "Candidate user ID is required")
    private String candidateUserId;

}

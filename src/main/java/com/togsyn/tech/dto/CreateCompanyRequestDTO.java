package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateCompanyRequestDTO {

    @NotBlank(message = "Company name is required")
    private String companyName;

    // Optional — which category this employer belongs to.
    private Long skillId;

}

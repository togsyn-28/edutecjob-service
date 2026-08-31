package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class SocialProvisionRequestDTO {

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9]{6,15}$", message = "Enter a valid phone number")
    private String phone;

    @NotNull(message = "Please select a country")
    private Long mobileCountryId;

}

package com.togsyn.tech.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.List;

@Data
public class SignupRequestDTO {

    @NotBlank(message = "First name is required")
    @Size(min = 1, max = 50, message = "First name must be between 1 and 50 characters")
    @Pattern(regexp = "^[\\p{L} '-]+$", message = "First name contains invalid characters")
    private String firstName;
    @NotBlank(message = "Last name is required")
    @Size(min = 1, max = 50, message = "Last name must be between 1 and 50 characters")
    @Pattern(regexp = "^[\\p{L} '-]+$", message = "Last name contains invalid characters")
    private String lastName;
    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9]{6,15}$", message = "Enter a valid phone number")
    private String phone;
    @NotNull(message = "Please select a country")
    private Long mobileCountryId;
    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    @Size(max = 254, message = "Email is too long")
    private String email;
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
    @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&]).{8,}$", message = "Password must contain uppercase, lowercase, number and special character")
    private String password;
    @NotEmpty(message = "Please select at least one role")
    private List<@NotBlank String> role;

    // Marketing-attribution UTM parameters (Priority 5, launch-readiness
    // remediation) -- all optional, straight from the landing page's own
    // query string (see frontend's UtmAttributionService), so none of the
    // other validation groups above apply. Constrained to a safe
    // alphanumeric-plus-punctuation charset and a short max length purely
    // because these are client-supplied and get stored/logged -- not
    // because a real campaign tag is ever expected to need more, and
    // specifically to block log-injection (newlines) or oversized junk,
    // not to validate "real" UTM values.
    @Size(max = 100, message = "signupSource is too long")
    @Pattern(regexp = "^[\\w.\\- ]*$", message = "signupSource contains invalid characters")
    private String signupSource;
    @Size(max = 100, message = "signupMedium is too long")
    @Pattern(regexp = "^[\\w.\\- ]*$", message = "signupMedium contains invalid characters")
    private String signupMedium;
    @Size(max = 100, message = "signupCampaign is too long")
    @Pattern(regexp = "^[\\w.\\- ]*$", message = "signupCampaign contains invalid characters")
    private String signupCampaign;

}
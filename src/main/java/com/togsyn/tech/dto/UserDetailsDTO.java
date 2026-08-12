package com.togsyn.tech.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Data
public class UserDetailsDTO {

    @NotBlank(message = "userId is required")
    private String userId;

    private Long id;

    @NotBlank(message = "firstName is required")
    private String firstName;

    private String lastName;

    @NotBlank(message = "email is required")
    @Email(message = "email must be a valid email address")
    private String email;

    @Pattern(regexp = "^[0-9+\\-\\s]{7,15}$", message = "phone must be a valid phone number")
    private String phone;

    private String dialCode;
    private String countryName;
    @Size(max = 30000, message = "profilePhoto exceeds maximum allowed size")
    private String profilePhoto;
    private Boolean active;

    @Valid
    private AddressDTO address;

    private WalletDTO wallet;          // see note below
    private List<String> roles;

    private Long viewsReceived;        // see note below
    private Long viewsMade;            // see note below

    private LocalDateTime createdDate;
    private LocalDateTime updatedDate;

    @Valid
    private TeacherProfileDTO teacherProfile;

    @Valid
    private StudentProfileDTO studentProfile;

    @Valid
    private JobSeekerProfileDTO jobSeekerProfile;

    @Valid
    private RecruiterProfileDTO recruiterProfile;
}
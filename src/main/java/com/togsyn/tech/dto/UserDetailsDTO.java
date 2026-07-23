package com.togsyn.tech.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;


@Data
public class UserDetailsDTO {

    private Long id;

    private String userId;

    private String firstName;

    private String lastName;

    private String email;

    private String phone;

    private String dialCode;

    private String countryName;

    private String profilePhoto;

    private Boolean active;

    private AddressDTO address;

    private WalletDTO wallet;

    private List<String> roles;

    private Long viewsReceived;

    private Long viewsMade;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;

    private TeacherProfileDTO teacherProfile;

    private StudentProfileDTO studentProfile;

    private JobSeekerProfileDTO jobSeekerProfile;

    private RecruiterProfileDTO recruiterProfile;
}


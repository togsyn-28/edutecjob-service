package com.togsyn.tech.dto;

import lombok.Data;

import java.util.List;
@Data
public class SignupRequestDTO {

    private String firstName;
    private String lastName;
    private String phone;
    private String email;
    private String password;
    private List<String> role;
}

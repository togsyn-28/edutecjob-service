package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Data
public class MasterValueRequest {
    @NotBlank(message = "Type is required")
    private String type;

    @NotBlank(message = "Value is required")
    private String value;
}

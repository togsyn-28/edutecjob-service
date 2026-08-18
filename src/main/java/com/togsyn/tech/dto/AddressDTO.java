package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
@Data
public class AddressDTO {
    private Long addressId;

    @NotBlank(message = "addressLine1 is required")
    private String addressLine1;

    private String addressLine2;

    @NotBlank(message = "country is required")
    @JsonProperty("country")
    private String countryCode;
    private String countryName;

    @NotBlank(message = "state is required")
    private String stateCode;
    private String stateName;

    @NotBlank(message = "city is required")
    private String city;
    private String cityName;

    @Pattern(regexp = "^[0-9]{4,10}$", message = "zipCode must be numeric, 4-10 digits")
    private String zipCode;
}
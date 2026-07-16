package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class AddressDTO {
    private Long addressId;
    private String addressLine1;
    private String addressLine2;

    @JsonProperty("country")
    private String countryCode;
    private String stateCode;

    private String city;
    private String zipCode;
}

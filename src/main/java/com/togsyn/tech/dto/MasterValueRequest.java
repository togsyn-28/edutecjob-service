package com.togsyn.tech.dto;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Data
public class MasterValueRequest {
    private String type;
    private String value;
}

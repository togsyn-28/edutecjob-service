package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Data
public class ApplyJobDTO {

    @NotNull(message = "Job ID is required")
    private Long jobId;
    private String userId;

}

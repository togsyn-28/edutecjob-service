package com.togsyn.tech.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SaveJobDTO {

    private String userId;
    @NotBlank(message = "JobID is required")
    private String jobId;

    private Boolean externalJob;
    @NotBlank(message = "Title is required")
    private String title;

    private String companyName;

    private String location;

    private String applyUrl;

}

package com.togsyn.tech.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SaveJobDTO {

    private String userId;

    private String jobId;

    private Boolean externalJob;

    private String title;

    private String companyName;

    private String location;

    private String applyUrl;

}

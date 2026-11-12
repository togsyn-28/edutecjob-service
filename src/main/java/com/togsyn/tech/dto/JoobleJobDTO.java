package com.togsyn.tech.dto;

import lombok.Data;

// Shape confirmed via a live call against the real Jooble API, not just
// docs -- notably flatter than Adzuna's: location/salary are free-text
// strings (no structured min/max or nested location object), and id is a
// 64-bit signed number (seen negative in practice, not just large positive
// ones).
@Data
public class JoobleJobDTO {

    private Long id;

    private String title;

    private String company;

    private String location;

    private String snippet;

    private String salary;

    private String type;

    private String source;

    private String link;

    private String updated;
}

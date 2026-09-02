package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "companies")
@Getter
@Setter
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "company_name")
    private String companyName;
    private Boolean active;
    // Which category this employer belongs to (e.g. a hospital under
    // Healthcare) — null means universal (currently only the "Other" row).
    @Column(name = "skill_id")
    private Long skillId;

}

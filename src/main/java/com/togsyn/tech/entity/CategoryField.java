package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "category_fields")
@Getter
@Setter
public class CategoryField {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)

    private Long id;

    @Column(name = "skill_id", nullable = false)

    private Long skillId;

    @Column(name = "field_label", nullable = false)

    private String fieldLabel;

    @Column(name = "field_key", nullable = false)

    private String fieldKey;

    @Column(name = "field_type", nullable = false)
    private String fieldType;

    @Column(nullable = false)
    private Boolean mandatory;

    @Column(name = "profile_type", nullable = false)
    private String profileType;

    @Column(name = "display_order")
    private Integer displayOrder;

    @Column(name = "recruiter_visible")
    private Boolean recruiterVisible;

    private Boolean active;
}

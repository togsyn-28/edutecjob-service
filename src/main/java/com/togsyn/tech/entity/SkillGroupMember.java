package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

// Links an umbrella subskill (e.g. "Backend Development") to the specific
// technology subskills that belong under it (Java, Spring Boot, ...), so
// searching for the umbrella term can match candidates tagged with any of
// its members instead of requiring the literal umbrella string on a profile.
@Entity
@Table(name = "skill_group_members")
@Getter
@Setter
public class SkillGroupMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_subskill_id", nullable = false)
    private Long groupSubskillId;

    @Column(name = "member_subskill_id", nullable = false)
    private Long memberSubskillId;

}

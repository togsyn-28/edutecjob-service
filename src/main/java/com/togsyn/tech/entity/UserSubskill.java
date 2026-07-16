package com.togsyn.tech.entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "user_subskills")
@Getter
@Setter
public class UserSubskill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Link to user
    @ManyToOne
    @JoinColumn(name = "user_id", referencedColumnName = "id")
    @JsonBackReference
    private UserDetails userDetails;

    // Link to skill
    @ManyToOne
    @JoinColumn(name = "skill_id", referencedColumnName = "id")
    private Skill skill;

    // Link to subskill
    @ManyToOne
    @JoinColumn(name = "subskill_id", referencedColumnName = "id")
    private SubSkill subskill;

}


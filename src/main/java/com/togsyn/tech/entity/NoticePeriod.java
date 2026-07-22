package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "notice_periods")
@Getter
@Setter
public class NoticePeriod {

    @Id

    @GeneratedValue(strategy = GenerationType.IDENTITY)

    private Long id;

    @Column(name = "notice_period_name")

    private String noticePeriodName;

    private Boolean active;
}

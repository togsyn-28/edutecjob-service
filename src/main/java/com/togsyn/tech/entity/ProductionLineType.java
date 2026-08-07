package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "production_line_types")
@Getter
@Setter
public class ProductionLineType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "production_line_type_name")
    private String productionLineTypeName;

    private Boolean active;
}

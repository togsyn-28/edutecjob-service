package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "preferred_sales_types")
public class PreferredSalesType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "preferred_sales_type_name")
    private String preferredSalesTypeName;
    private Boolean active;

}

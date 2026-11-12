package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "countries")
@Getter
@Setter
public class Country {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String countryCode;
    private String countryName;
    @Column(name = "dial_code")
    private String dialCode;
    @Column(name = "currency_code")
    private String currencyCode;

}

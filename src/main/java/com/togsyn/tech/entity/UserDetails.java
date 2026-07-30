package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

@Entity
@Table(name = "user_details")
@Getter
@Setter
public class UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", unique = true)
    private String userId;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(unique = true)
    private String email;

    private String phone;

    @Column(columnDefinition = "TEXT")
    private String profilePhoto;

    private Boolean active = true;

    @OneToOne(mappedBy = "userDetails", cascade = CascadeType.ALL)
    private Address address;

    @ManyToOne
    @JoinColumn(name = "mobile_country_id")
    private Country mobileCountry;

    @OneToOne(mappedBy = "userDetails",
            cascade = CascadeType.ALL)
    private Wallet wallet;

    @OneToMany(mappedBy = "userDetails", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<UserRole> userRoles = new ArrayList<>();

    @OneToOne(mappedBy = "userDetails", cascade = CascadeType.ALL)
    private TeacherProfile teacherProfile;

    @OneToOne(mappedBy = "userDetails", cascade = CascadeType.ALL)
    private StudentProfile studentProfile;

    @OneToOne(mappedBy = "userDetails", cascade = CascadeType.ALL)
    private JobSeekerProfile jobSeekerProfile;

    @OneToOne(mappedBy = "userDetails", cascade = CascadeType.ALL)
    private RecruiterProfile recruiterProfile;

    @CreationTimestamp
    private LocalDateTime createdDate;

    @UpdateTimestamp
    private LocalDateTime updatedDate;

    @Column(name = "deleted")
    private Boolean deleted = false;
}
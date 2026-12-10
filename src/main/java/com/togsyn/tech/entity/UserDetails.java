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
    @OneToOne(mappedBy = "userDetails", cascade = CascadeType.ALL)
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
    // "LOCAL" (our own signup form) or "GOOGLE" (federated via Keycloak IdP
    // broker). Only LOCAL accounts are ever subject to the email
    // verification grace-period sweep — see EmailVerificationEnforcementService.
    @Column(name = "auth_provider")
    private String authProvider = "LOCAL";
    // Whether the email-verification grace period has already been resolved
    // for this account (either they verified, or the 48h grace period
    // expired and we set the Keycloak required action). Defaults to true so
    // existing accounts (migrated before this column existed) and Google
    // logins are never picked up by the sweep — only signup() explicitly
    // flips this to false for new local signups.
    @Column(name = "email_verification_enforced")
    private Boolean emailVerificationEnforced = true;
    // Marketing-attribution UTM parameters, captured at signup time from
    // the landing page's own query string -- null for every account
    // created before this field existed, and for any signup where no
    // utm_* parameters were present (a direct visit). See
    // SignUpService.buildUser() for where these are set.
    @Column(name = "signup_source")
    private String signupSource;
    @Column(name = "signup_medium")
    private String signupMedium;
    @Column(name = "signup_campaign")
    private String signupCampaign;
    // Updated (throttled, at most once/minute) by LastSeenTrackingFilter on
    // every authenticated request -- the only real activity signal in this
    // schema, since auth is stateless JWT validation with no login event
    // the backend ever observes. Null until this user's first authenticated
    // request after this column existed. See AdminController.getStats()'s
    // activeUsersToday/currentlyOnline for how this is used.
    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt;

}
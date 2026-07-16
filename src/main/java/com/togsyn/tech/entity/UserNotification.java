package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_notification")
@Getter
@Setter
public class UserNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "receiver_id")
    private UserDetails receiver;

    @ManyToOne
    @JoinColumn(name = "target_id")
    private UserDetails targetUser;


    @Column(name = "flag")
    private String flag;

    @Column(length = 500)
    private String message;

    @CreationTimestamp
    @Column(name = "created_date")
    private LocalDateTime createdDate;

}

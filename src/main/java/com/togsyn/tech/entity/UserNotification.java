package com.togsyn.tech.entity;


import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_notification")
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



    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }



    public String getFlag() {
        return flag;
    }

    public void setFlag(String flag) {
        this.flag = flag;
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public void setCreatedDate(LocalDateTime createdDate) {
        this.createdDate = createdDate;
    }

    public UserDetails getReceiver() {
        return receiver;
    }

    public void setReceiver(UserDetails receiver) {
        this.receiver = receiver;
    }

    public UserDetails getTargetUser() {
        return targetUser;
    }

    public void setTargetUser(UserDetails targetUser) {
        this.targetUser = targetUser;
    }
}

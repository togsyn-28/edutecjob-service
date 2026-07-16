package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "view_count")
@Getter
@Setter
public class ViewCount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "viewed_at", nullable = false)
    private LocalDateTime viewedAt = LocalDateTime.now();

    // Numeric foreign key to user_details.id
    @ManyToOne
    @JoinColumn(name = "viewer_id", referencedColumnName = "id", nullable = false)
    private UserDetails viewer;

    @ManyToOne
    @JoinColumn(name = "viewed_id", referencedColumnName = "id", nullable = false)
    private UserDetails viewed;

}

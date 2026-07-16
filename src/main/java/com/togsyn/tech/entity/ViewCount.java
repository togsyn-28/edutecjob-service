package com.togsyn.tech.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "view_count")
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



    // ===== GETTERS & SETTERS =====
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public UserDetails getViewer() { return viewer; }
    public void setViewer(UserDetails viewer) { this.viewer = viewer; }

    public UserDetails getViewed() { return viewed; }
    public void setViewed(UserDetails viewed) { this.viewed = viewed; }

    public LocalDateTime getViewedAt() { return viewedAt; }
    public void setViewedAt(LocalDateTime viewedAt) { this.viewedAt = viewedAt; }
}

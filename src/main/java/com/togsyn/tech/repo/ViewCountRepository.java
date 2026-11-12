package com.togsyn.tech.repo;

import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.ViewCount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ViewCountRepository extends JpaRepository<ViewCount, Long> {

    long countByViewed(UserDetails viewed);

    long countByViewer(UserDetails viewer);

    List<ViewCount> findByViewed_UserIdOrderByViewedAtDesc(String userId);
}

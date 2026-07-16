package com.togsyn.tech.repo;
import java.util.List;
import java.util.Optional;

import com.togsyn.tech.entity.UserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserDetailsRepository extends JpaRepository<UserDetails, Long> , JpaSpecificationExecutor<UserDetails> {

//    List<UserDetails> findByRole(String role);
    UserDetails findByEmail(String email);
    UserDetails findByUserId(String userId);
//    Page<UserDetails> findByRole(String role, Pageable pageable);

}

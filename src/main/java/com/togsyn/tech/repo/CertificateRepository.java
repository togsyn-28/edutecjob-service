package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {
    List<Certificate> findByUserDetails_IdOrderByIssuedAtDesc(Long userDetailsId);

    // Public lookup for the no-login verification page -- never exposes
    // the numeric id, only this unique code.
    Optional<Certificate> findByVerificationCode(String verificationCode);
}

package com.togsyn.tech.repo;

import com.togsyn.tech.entity.MachineExpertise;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MachineExpertiseRepository extends JpaRepository<MachineExpertise, Long> {
    Optional<MachineExpertise>
    findByExpertiseNameIgnoreCase(
            String expertiseName
    );
}

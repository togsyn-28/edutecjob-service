package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Country;
import com.togsyn.tech.entity.State;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StateRepository  extends JpaRepository<State, Long>{
    List<State> findByCountryId(Long countryId);
    }

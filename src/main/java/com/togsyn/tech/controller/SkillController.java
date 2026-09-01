package com.togsyn.tech.controller;

import com.togsyn.tech.dto.CreateSkillRequest;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.InvalidRequestException;
import com.togsyn.tech.repo.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SkillController {


    private final SkillRepository skillRepository;
    private final CityRepository cityRepository;
    private final SubSkillRepository subSkillRepository;
    private final CountryRepository countryRepository;
    private final StateRepository stateRepository;

    public SkillController(SkillRepository skillRepository,
                           CityRepository cityRepository,
                           SubSkillRepository subSkillRepository,
                           CountryRepository countryRepository,
                           StateRepository stateRepository) {
        this.skillRepository = skillRepository;
        this.cityRepository = cityRepository;
        this.subSkillRepository = subSkillRepository;
        this.countryRepository=countryRepository;
        this.stateRepository=stateRepository;
    }

    @GetMapping("/skills")
    public List<Skill> getSkills() {
        return skillRepository.findAllByOrderBySkillNameAsc();
    }

    // Lets a user unblocked by "my category isn't in the list" create their
    // own — used by the "Other" option on Post Job. Case-insensitive
    // uniqueness check so "IT & Software" and "it & software" can't both
    // exist; the resulting category is immediately visible everywhere else
    // that reads from skills (Post Job, Candidate Search, More Information)
    // since it's the same table, no separate approval step.
    @PostMapping("/skills")
    public ResponseEntity<Skill> createSkill(@Valid @RequestBody CreateSkillRequest request) {
        String trimmedName = request.getSkillName().trim();
        skillRepository.findBySkillNameIgnoreCase(trimmedName).ifPresent(existing -> {
            throw new InvalidRequestException("\"" + trimmedName + "\" already exists as a category. Please select it from the list instead.");
        });
        Skill skill = new Skill();
        skill.setSkillName(trimmedName);
        Skill saved = skillRepository.save(skill);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
    @GetMapping("/skills/{skillId}/subskills")
    public List<SubSkill> getSubSkills(@PathVariable Long skillId) {
        return subSkillRepository.findBySkillId(skillId);
    }

    @GetMapping("/countries")
    public List<Country> getCountries() {
        return countryRepository.findAll();
    }

    @GetMapping("/states/{countryId}")
    public List<State> getStates(@PathVariable Long countryId) {
        return stateRepository.findByCountryId(countryId);
    }

    @GetMapping("/cities/{stateId}")
    public List<City> getCities(@PathVariable Long stateId) {
        return cityRepository.findByStateId(stateId);
    }
}

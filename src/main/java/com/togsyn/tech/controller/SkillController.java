package com.togsyn.tech.controller;

import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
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
        return skillRepository.findAll();
    }
    @GetMapping("/skills/{skillId}/subskills")
    public List<SubSkill> getSubSkills(@PathVariable Long skillId) {
        return subSkillRepository.findBySkillId(skillId);
    }

    @GetMapping("/countries")
    public List<Country> getCountries() {
        return countryRepository.findAll();
    }

    // ✅ Get states by countryId
    @GetMapping("/states/{countryId}")
    public List<State> getStates(@PathVariable Long countryId) {
        return stateRepository.findByCountryId(countryId);
    }

    // ✅ Get cities by stateId
    @GetMapping("/cities/{stateId}")
    public List<City> getCities(@PathVariable Long stateId) {
        return cityRepository.findByStateId(stateId);
    }
}

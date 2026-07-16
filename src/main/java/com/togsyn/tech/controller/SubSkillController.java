package com.togsyn.tech.controller;

import com.togsyn.tech.entity.SubSkill;
import com.togsyn.tech.repo.SubSkillRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/subskills")
public class SubSkillController {

    private final SubSkillRepository repo;

    public SubSkillController(SubSkillRepository repo) {
        this.repo = repo;
    }

    // ✅ Get all subskills
    @GetMapping
    public List<SubSkill> getAllSubSkills() {
        return repo.findAll();
    }

    // ✅ Get subskills based on skill (DEPENDENT DROPDOWN)
    @GetMapping("/by-skill/{skillId}")
    public List<SubSkill> getBySkill(@PathVariable Long skillId) {
        return repo.findBySkillId(skillId);
    }
}
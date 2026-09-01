package com.togsyn.tech.controller;

import com.togsyn.tech.dto.CreateSubSkillRequest;
import com.togsyn.tech.entity.Skill;
import com.togsyn.tech.entity.SubSkill;
import com.togsyn.tech.exception.InvalidRequestException;
import com.togsyn.tech.repo.SkillRepository;
import com.togsyn.tech.repo.SubSkillRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/subskills")
public class SubSkillController {

    private final SubSkillRepository repo;
    private final SkillRepository skillRepository;

    public SubSkillController(SubSkillRepository repo, SkillRepository skillRepository) {
        this.repo = repo;
        this.skillRepository = skillRepository;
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

    // Used by the "Other" category flow on Post Job: free-typed skill tags
    // get persisted as real subskills under the new category. Idempotent —
    // if the same name already exists under that skill (e.g. the user
    // retries after a partial failure), reuses the existing row instead of
    // creating a duplicate.
    @PostMapping
    public ResponseEntity<SubSkill> createSubSkill(@Valid @RequestBody CreateSubSkillRequest request) {
        Skill skill = skillRepository.findById(request.getSkillId())
                .orElseThrow(() -> new InvalidRequestException("Category not found for skillId=" + request.getSkillId()));
        String trimmedName = request.getName().trim();
        SubSkill existing = repo.findBySkillIdAndNameIgnoreCase(request.getSkillId(), trimmedName).orElse(null);
        if (existing != null) {
            return ResponseEntity.ok(existing);
        }
        SubSkill subSkill = new SubSkill();
        subSkill.setName(trimmedName);
        subSkill.setSkill(skill);
        SubSkill saved = repo.save(subSkill);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
}
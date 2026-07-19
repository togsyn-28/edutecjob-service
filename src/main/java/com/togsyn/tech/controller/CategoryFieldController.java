package com.togsyn.tech.controller;

import com.togsyn.tech.dto.JobSeekerDynamicDataDTO;
import com.togsyn.tech.entity.CategoryField;
import com.togsyn.tech.service.CategoryFieldService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/category-fields")
public class CategoryFieldController {

    private final CategoryFieldService categoryFieldService;

    public CategoryFieldController(
            CategoryFieldService categoryFieldService) {

        this.categoryFieldService = categoryFieldService;
    }

    @GetMapping("/{skillId}")
    public ResponseEntity<List<CategoryField>> getCategoryFields(
            @PathVariable Long skillId) {

        return ResponseEntity.ok(
                categoryFieldService.getCategoryFields(skillId)
        );
    }

    @PostMapping("/dynamic-data")
    public ResponseEntity<?> saveDynamicData(
            @RequestBody JobSeekerDynamicDataDTO dto) {

        categoryFieldService
                .saveDynamicData(dto);

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message",
                        "Dynamic data saved successfully"
                )
        );
    }
    @GetMapping("/dynamic-data/{userId}/{skillId}")
    public ResponseEntity<?> getDynamicData(
            @PathVariable String userId,
            @PathVariable Long skillId) {

        return ResponseEntity.ok(
                categoryFieldService.getDynamicData(
                        userId,
                        skillId
                )
        );
    }
}
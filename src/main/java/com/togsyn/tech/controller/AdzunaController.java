package com.togsyn.tech.controller;

import com.togsyn.tech.dto.AdzunaResponseDTO;
import com.togsyn.tech.dto.JobSearchResponseDTO;
import com.togsyn.tech.service.AdzunaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/adzuna")
public class AdzunaController {

    private final AdzunaService adzunaService;

    public AdzunaController(
            AdzunaService adzunaService) {

        this.adzunaService = adzunaService;
    }

    @GetMapping("/search")
    public ResponseEntity<List<JobSearchResponseDTO>>
    searchJobs(
            @RequestParam String keyword,
            @RequestParam String location,
            @RequestParam(required = false) String category) {

        return ResponseEntity.ok(
                adzunaService.getJobs(
                        keyword,
                        location,
                        category));
    }
}
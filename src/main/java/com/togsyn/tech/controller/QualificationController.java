package com.togsyn.tech.controller;

import com.togsyn.tech.entity.Qualification;
import com.togsyn.tech.repo.QualificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/qualifications")
public class QualificationController {

    @Autowired
    private QualificationRepository qualificationRepository;

    @GetMapping
    public List<Qualification> getAllQualifications() {
        return qualificationRepository.findAll();
    }
}




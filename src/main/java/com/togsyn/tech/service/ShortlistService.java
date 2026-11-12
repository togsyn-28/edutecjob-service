package com.togsyn.tech.service;

import com.togsyn.tech.dto.ShortlistedCandidateDTO;
import com.togsyn.tech.entity.CandidateShortlist;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.CandidateShortlistRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShortlistService {

    private final CandidateShortlistRepository candidateShortlistRepository;
    private final UserDetailsRepository userDetailsRepository;

    @Transactional
    public String shortlistCandidate(String recruiterUserId, String candidateUserId) {
        log.info("Shortlist requested :: recruiter={} candidate={}", recruiterUserId, candidateUserId);
        if (candidateShortlistRepository.existsByRecruiterUserIdAndCandidateUserId(recruiterUserId, candidateUserId)) {
            log.debug("Candidate already shortlisted :: recruiter={} candidate={}", recruiterUserId, candidateUserId);
            return "Candidate already shortlisted";
        }
        CandidateShortlist shortlist = new CandidateShortlist();
        shortlist.setRecruiterUserId(recruiterUserId);
        shortlist.setCandidateUserId(candidateUserId);
        shortlist.setShortlistedAt(LocalDateTime.now());
        candidateShortlistRepository.save(shortlist);
        log.info("Candidate shortlisted successfully :: recruiter={} candidate={}", recruiterUserId, candidateUserId);
        return "Candidate shortlisted successfully";
    }

    public Long getShortlistedCount(String recruiterUserId) {
        log.debug("Fetching shortlisted count :: recruiter={}", recruiterUserId);
        return candidateShortlistRepository.countByRecruiterUserId(recruiterUserId);
    }

    public List<ShortlistedCandidateDTO> getShortlistedCandidates(String recruiterUserId) {
        log.debug("Fetching shortlisted candidates :: recruiter={}", recruiterUserId);
        List<CandidateShortlist> shortlist = candidateShortlistRepository.findByRecruiterUserId(recruiterUserId);
        List<ShortlistedCandidateDTO> result = new ArrayList<>();
        for (CandidateShortlist item : shortlist) {
            UserDetails candidate = userDetailsRepository.findByUserId(item.getCandidateUserId());
            if (candidate == null) {
                log.warn("Shortlisted candidate not found, skipping :: recruiter={} candidate={}", recruiterUserId, item.getCandidateUserId());
                continue;
            }
            ShortlistedCandidateDTO dto = new ShortlistedCandidateDTO();
            dto.setUserId(candidate.getUserId());
            dto.setFullName(candidate.getFirstName() + " " + candidate.getLastName());
            if (candidate.getJobSeekerProfile() != null) {
                dto.setProfileId(candidate.getJobSeekerProfile().getId());
                dto.setLocation(candidate.getJobSeekerProfile().getCurrentLocation());
            } else {
                dto.setLocation("");
            }
            if (candidate.getJobSeekerProfile() != null) {
                dto.setHeadline(candidate.getJobSeekerProfile().getHeadLine());
            } else {
                dto.setHeadline("");
            }
            result.add(dto);
        }
        log.debug("Shortlisted candidates resolved :: recruiter={} count={}", recruiterUserId, result.size());
        return result;
    }

    @Transactional
    public String removeShortlist(String recruiterUserId, String candidateUserId) {
        log.info("Removing shortlist entry :: recruiter={} candidate={}", recruiterUserId, candidateUserId);
        candidateShortlistRepository.deleteByRecruiterUserIdAndCandidateUserId(recruiterUserId, candidateUserId);
        log.info("Shortlist entry removed :: recruiter={} candidate={}", recruiterUserId, candidateUserId);
        return "Shortlist removed successfully";
    }
}

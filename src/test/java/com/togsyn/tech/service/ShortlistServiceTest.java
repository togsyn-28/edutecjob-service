package com.togsyn.tech.service;

import com.togsyn.tech.dto.ShortlistedCandidateDTO;
import com.togsyn.tech.entity.CandidateShortlist;
import com.togsyn.tech.entity.JobSeekerProfile;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.repo.CandidateShortlistRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShortlistServiceTest {

    @Mock
    private CandidateShortlistRepository candidateShortlistRepository;
    @Mock
    private UserDetailsRepository userDetailsRepository;
    private ShortlistService service;
    private static final String RECRUITER_ID = "recruiter-1";
    private static final String CANDIDATE_ID = "candidate-1";

    @BeforeEach
    void setUp() {
        service = new ShortlistService(candidateShortlistRepository, userDetailsRepository);
        ReflectionTestUtils.setField(service, "candidateShortlistRepository", candidateShortlistRepository);
        ReflectionTestUtils.setField(service, "userDetailsRepository", userDetailsRepository);
    }

    @Test
    void shortlistCandidate_ShouldSave_WhenNotAlreadyShortlisted() {
        when(candidateShortlistRepository.existsByRecruiterUserIdAndCandidateUserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        String result = service.shortlistCandidate(RECRUITER_ID, CANDIDATE_ID);
        assertThat(result).isEqualTo("Candidate shortlisted successfully");
        verify(candidateShortlistRepository).save(any(CandidateShortlist.class));
    }

    @Test
    void shortlistCandidate_ShouldReturnAlreadyShortlisted_WhenDuplicate() {
        when(candidateShortlistRepository.existsByRecruiterUserIdAndCandidateUserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(true);
        String result = service.shortlistCandidate(RECRUITER_ID, CANDIDATE_ID);
        assertThat(result).isEqualTo("Candidate already shortlisted");
        verify(candidateShortlistRepository, never()).save(any());
    }

    @Test
    void getShortlistedCount_ShouldReturnCount() {
        when(candidateShortlistRepository.countByRecruiterUserId(RECRUITER_ID)).thenReturn(3L);
        assertThat(service.getShortlistedCount(RECRUITER_ID)).isEqualTo(3L);
    }

    @Test
    void removeShortlist_ShouldReturnSuccessMessage() {
        String result = service.removeShortlist(RECRUITER_ID, CANDIDATE_ID);
        assertThat(result).isEqualTo("Shortlist removed successfully");
        verify(candidateShortlistRepository).deleteByRecruiterUserIdAndCandidateUserId(RECRUITER_ID, CANDIDATE_ID);
    }

    @Test
    void getShortlistedCandidates_ShouldSkipMissingCandidates() {
        CandidateShortlist entry = new CandidateShortlist();
        entry.setCandidateUserId(CANDIDATE_ID);
        when(candidateShortlistRepository.findByRecruiterUserId(RECRUITER_ID)).thenReturn(List.of(entry));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(null);
        List<ShortlistedCandidateDTO> result = service.getShortlistedCandidates(RECRUITER_ID);
        assertThat(result).isEmpty();
    }

    @Test
    void getShortlistedCandidates_ShouldMapCandidateDetails() {
        CandidateShortlist entry = new CandidateShortlist();
        entry.setCandidateUserId(CANDIDATE_ID);
        UserDetails candidate = new UserDetails();
        JobSeekerProfile profile = new JobSeekerProfile();
        profile.setId(1L);
        candidate.setJobSeekerProfile(profile);
        candidate.setUserId(CANDIDATE_ID);
        candidate.setFirstName("Jane");
        candidate.setLastName("Doe");
        when(candidateShortlistRepository.findByRecruiterUserId(RECRUITER_ID)).thenReturn(List.of(entry));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        List<ShortlistedCandidateDTO> result = service.getShortlistedCandidates(RECRUITER_ID);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getFullName()).isEqualTo("Jane Doe");
        assertThat(result.get(0).getLocation()).isNull();
    }

    @Test
    void getShortlistedCandidates_ShouldNotThrow_WhenCandidateHasNoJobSeekerProfile() {
        CandidateShortlist entry = new CandidateShortlist();
        entry.setCandidateUserId(CANDIDATE_ID);
        UserDetails candidate = new UserDetails();
        candidate.setJobSeekerProfile(null);
        candidate.setUserId(CANDIDATE_ID);
        candidate.setFirstName("Jane");
        candidate.setLastName("Doe");
        when(candidateShortlistRepository.findByRecruiterUserId(RECRUITER_ID)).thenReturn(List.of(entry));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        List<ShortlistedCandidateDTO> result = service.getShortlistedCandidates(RECRUITER_ID);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProfileId()).isNull();
        assertThat(result.get(0).getLocation()).isEqualTo("");
        assertThat(result.get(0).getHeadline()).isEqualTo("");
    }
}

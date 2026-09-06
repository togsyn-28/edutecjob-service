package com.togsyn.tech.controller;

import com.togsyn.tech.entity.Job;
import com.togsyn.tech.repo.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SitemapControllerTest {

    @Mock
    private JobRepository jobRepository;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SitemapController controller = new SitemapController(jobRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void sitemap_ShouldIncludeStaticRoutes_AndActiveJobs() throws Exception {
        Job job = new Job();
        job.setId(42L);
        job.setCreatedAt(LocalDateTime.of(2026, 1, 15, 10, 0));
        when(jobRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(job));

        mockMvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/xml"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<loc>https://www.edutecjob.com/</loc>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<loc>https://www.edutecjob.com/jobs</loc>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<loc>https://www.edutecjob.com/jobs/42</loc>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<lastmod>2026-01-15</lastmod>")));
    }

    @Test
    void sitemap_ShouldOmitLastmod_WhenJobHasNoCreatedAt() throws Exception {
        Job job = new Job();
        job.setId(7L);
        job.setCreatedAt(null);
        when(jobRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of(job));

        mockMvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<loc>https://www.edutecjob.com/jobs/7</loc>")));
    }

    @Test
    void sitemap_ShouldReturnOnlyStaticRoutes_WhenNoActiveJobs() throws Exception {
        when(jobRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of());

        mockMvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<loc>https://www.edutecjob.com/login</loc>")));
    }
}

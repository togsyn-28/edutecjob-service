package com.togsyn.tech.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

// https://api.lever.co/v0/postings/{company}?mode=json -- public, no API
// key required for reads. Verified live (Palantir, Spotify). Root response
// is a plain JSON array of these, not wrapped in an object (unlike
// Greenhouse's {"jobs":[...]}).
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class LeverJobDTO {
    private String id;
    private String text; // job title
    private String hostedUrl; // the company's own Lever-hosted apply page
    private Long createdAt; // epoch millis
    private LeverCategoriesDTO categories;
}

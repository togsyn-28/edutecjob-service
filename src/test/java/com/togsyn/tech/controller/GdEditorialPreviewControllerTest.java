package com.togsyn.tech.controller;

import com.togsyn.tech.config.GdEditorialPreviewConfiguration;
import com.togsyn.tech.config.SecurityConfig;
import com.togsyn.tech.dto.GdEditorialPreviewDTOs.*;
import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.service.GdEditorialPreviewService;
import com.togsyn.tech.service.UserQueryService;
import com.togsyn.tech.utility.CorsProperties;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import java.time.Clock;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GdEditorialPreviewControllerTest {
    @Configuration @EnableWebMvc @EnableWebSecurity
    static class Web {
        @Bean CorsProperties cors(){return new CorsProperties();}
        @Bean JwtDecoder decoder(){return mock(JwtDecoder.class);}
        @Bean UserQueryService users(){UserQueryService u=mock(UserQueryService.class);var admin=new UserDetailsDTO();admin.setUserId("admin");admin.setActive(true);admin.setRoles(List.of("role_admin"));when(u.getUserByUserId("admin")).thenReturn(admin);return u;}
        @Bean GdEditorialPreviewService service(UserQueryService users){return new GdEditorialPreviewService(new GdEditorialPreviewService.Dataset(List.of(new Plan("SYNTHETIC","fp",50,Map.of("GK",15,"GENERAL_SCIENCE",15,"MATHS",15,"LOGICAL_REASONING",5),"DRAFT_UNAPPROVED_UNSCORED")),Map.of(),Map.of()),users,Clock.systemUTC(),new GdEditorialPreviewService.Limits(50,5,14400),()->{});}
    }
    AnnotationConfigWebApplicationContext context;MockMvc mvc;
    void start(String[] profiles,Map<String,Object> properties){context=new AnnotationConfigWebApplicationContext();context.setServletContext(new MockServletContext());context.getEnvironment().setActiveProfiles(profiles);context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",properties));context.register(Web.class,SecurityConfig.class,GdEditorialPreviewController.class);context.refresh();mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();}
    void enabled(){start(new String[]{"gd-editorial-preview"},Map.of("academy.gd-editorial-preview.enabled","true"));}
    @AfterEach void close(){if(context!=null)context.close();}
    @Test void defaultOffHasNoEndpoint() throws Exception {start(new String[]{"gd-editorial-preview"},Map.of());mvc.perform(get("/admin/editorial/gd/plans").with(jwt().jwt(j->j.subject("admin")))).andExpect(status().isNotFound());}
    @Test void missingProfileHasNoEndpoint() throws Exception {start(new String[]{"dev"},Map.of("academy.gd-editorial-preview.enabled","true"));mvc.perform(get("/admin/editorial/gd/plans").with(jwt().jwt(j->j.subject("admin")))).andExpect(status().isNotFound());}
    @Test void productionHasNoEndpoint() throws Exception {start(new String[]{"gd-editorial-preview","production"},Map.of("academy.gd-editorial-preview.enabled","true"));mvc.perform(get("/admin/editorial/gd/plans").with(jwt().jwt(j->j.subject("admin")))).andExpect(status().isNotFound());}
    @Test void unauthenticatedIs401() throws Exception {enabled();mvc.perform(get("/admin/editorial/gd/plans")).andExpect(status().isUnauthorized());}
    @Test void authenticatedStudentIs403() throws Exception {enabled();mvc.perform(get("/admin/editorial/gd/plans").with(jwt().jwt(j->j.subject("student")))).andExpect(status().isForbidden());}
    @Test void forgedJwtAuthorityDoesNotGrantAdmin() throws Exception {enabled();mvc.perform(get("/admin/editorial/gd/plans").with(jwt().jwt(j->j.subject("student")).authorities(()->"ROLE_ADMIN"))).andExpect(status().isForbidden());}
    @Test void adminGetsNoStoreMetadataWithoutKeys() throws Exception {enabled();mvc.perform(get("/admin/editorial/gd/plans").with(jwt().jwt(j->j.subject("admin")))).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$[0].questionCount").value(50)).andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("correctOptionId"))));}
    @Test void everyMutationAndResultRequiresAdmin() throws Exception {enabled();mvc.perform(post("/admin/editorial/gd/reviews").with(jwt().jwt(j->j.subject("student"))).contentType("application/json").content("{} ")).andExpect(status().isForbidden());mvc.perform(put("/admin/editorial/gd/reviews/x/responses/y").with(jwt().jwt(j->j.subject("student"))).contentType("application/json").content("{} ")).andExpect(status().isForbidden());mvc.perform(post("/admin/editorial/gd/reviews/x/finalize").with(jwt().jwt(j->j.subject("student")))).andExpect(status().isForbidden());mvc.perform(get("/admin/editorial/gd/reviews/x/result").with(jwt().jwt(j->j.subject("student")))).andExpect(status().isForbidden());mvc.perform(get("/admin/editorial/gd/reviews/x").with(jwt().jwt(j->j.subject("student")))).andExpect(status().isForbidden());}
    @Test void nonLoopbackConfigurationRejected(){var env=new org.springframework.mock.env.MockEnvironment();env.setActiveProfiles("gd-editorial-preview");env.setProperty("server.address","0.0.0.0");assertThrows(IllegalStateException.class,()->org.springframework.test.util.ReflectionTestUtils.invokeMethod(new GdEditorialPreviewConfiguration(),"gdEditorialPreviewService",env,mock(UserQueryService.class)));}
    @Test void productionAliasConfigurationRejected(){var env=new org.springframework.mock.env.MockEnvironment();env.setActiveProfiles("gd-editorial-preview","prod-east");env.setProperty("server.address","127.0.0.1");assertThrows(IllegalStateException.class,()->org.springframework.test.util.ReflectionTestUtils.invokeMethod(new GdEditorialPreviewConfiguration(),"gdEditorialPreviewService",env,mock(UserQueryService.class)));}
}

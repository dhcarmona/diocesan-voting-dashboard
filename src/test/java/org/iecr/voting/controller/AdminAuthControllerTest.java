package org.iecr.voting.controller;

import org.iecr.voting.config.AdminSessionAuthFilter;
import org.iecr.voting.config.SecurityConfig;
import org.iecr.voting.service.GatheringService;
import org.iecr.voting.service.VoterService;
import org.iecr.voting.service.VotingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.http.Cookie;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.springframework.security.test.context.support.WithMockUser;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({AdminAuthController.class, GatheringController.class})
@Import(SecurityConfig.class)
@TestPropertySource(properties = "admin.password=TestAdminPassword1234")
class AdminAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GatheringService gatheringService;

    @MockBean
    private VoterService voterService;

    @MockBean
    private VotingService votingService;

    @AfterEach
    void clearTokens() {
        AdminSessionAuthFilter.removeToken("test-token");
    }

    @Test
    void login_returns200WithValidPassword() throws Exception {
        mockMvc.perform(post("/api/admin/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"TestAdminPassword1234\"}"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Set-Cookie"));
    }

    @Test
    void login_returns401WithWrongPassword() throws Exception {
        mockMvc.perform(post("/api/admin/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void logout_returns200() throws Exception {
        mockMvc.perform(post("/api/admin/auth/logout")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    void protectedRoute_returns401WithoutToken() throws Exception {
        mockMvc.perform(get("/api/gatherings"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedRoute_returns200WithToken() throws Exception {
        AdminSessionAuthFilter.addToken("test-token");
        given(gatheringService.listGatherings()).willReturn(List.of());

        mockMvc.perform(get("/api/gatherings")
                        .cookie(new Cookie("admin_session", "test-token")))
                .andExpect(status().isOk());
    }
}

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

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({AdminAuthController.class, GatheringController.class})
@Import(SecurityConfig.class)
@TestPropertySource(properties = "admin.password=admin")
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
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void login_returns401WithWrongPassword() throws Exception {
        mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid password"));
    }

    @Test
    void logout_returns200() throws Exception {
        mockMvc.perform(post("/api/admin/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out"));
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
                        .header("X-Admin-Token", "test-token"))
                .andExpect(status().isOk());
    }
}

package com.gramconnect.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.gramconnect.config.SecurityConfig;
import com.gramconnect.exception.GlobalExceptionHandler;
import com.gramconnect.repository.UserRepository;
import com.gramconnect.security.JwtAuthenticationFilter;
import com.gramconnect.security.JwtService;
import com.gramconnect.security.RestAccessDeniedHandler;
import com.gramconnect.security.RestAuthenticationEntryPoint;

@WebMvcTest(HealthController.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({ SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class,
        RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class, GlobalExceptionHandler.class })
@TestPropertySource(properties = {
        "app.jwt.secret=phase3-test-secret-at-least-32-chars-long",
        "app.jwt.expiration-ms=3600000"
})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserRepository userRepository;

    @Test
    void healthEndpointReturnsUpStatus() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.application").value("GramConnect"))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}

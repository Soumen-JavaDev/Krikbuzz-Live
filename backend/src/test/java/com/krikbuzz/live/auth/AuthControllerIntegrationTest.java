package com.krikbuzz.live.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.security.JwtService;
import com.krikbuzz.live.security.UserPrincipal;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void cleanNonAdminUsers() {
        userRepository.findAll().stream()
                .filter(user -> user.getRole() != Role.ADMIN)
                .forEach(userRepository::delete);
    }

    @Test
    void signupSucceedsHashesPasswordAndSetsHttpOnlyCookie() throws Exception {
        String body = """
                {
                  "name": "Cricket Fan",
                  "email": "fan@example.com",
                  "password": "password123",
                  "role": "ADMIN"
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.id").isNotEmpty())
                .andExpect(jsonPath("$.user.name").value("Cricket Fan"))
                .andExpect(jsonPath("$.user.email").value("fan@example.com"))
                .andExpect(jsonPath("$.user.role").value("FAN"))
                .andReturn();

        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).isNotNull().contains("krikbuzz_token=").contains("HttpOnly");

        User persisted = userRepository.findByEmailIgnoreCase("fan@example.com").orElseThrow();
        assertThat(persisted.getRole()).isEqualTo(Role.FAN);
        assertThat(persisted.getPasswordHash()).isNotEqualTo("password123");
        assertThat(passwordEncoder.matches("password123", persisted.getPasswordHash())).isTrue();
    }

    @Test
    void signupRejectsDuplicateEmailCaseInsensitively() throws Exception {
        String first = """
                {"name": "Fan One", "email": "dup@example.com", "password": "password123"}
                """;
        String duplicate = """
                {"name": "Fan Two", "email": "DUP@example.com", "password": "password456"}
                """;

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(first))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicate))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this email already exists"));
    }

    @Test
    void signupRejectsInvalidPayload() throws Exception {
        String invalid = """
                {"name": "", "email": "not-an-email", "password": "123"}
                """;

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginSucceedsAndSupportsBearerAndCookieAuth() throws Exception {
        String signup = """
                {"name": "Virat Fan", "email": "virat@example.com", "password": "password123"}
                """;
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signup))
                .andExpect(status().isCreated());

        String login = """
                {"email": "virat@example.com", "password": "password123"}
                """;
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("virat@example.com"))
                .andExpect(jsonPath("$.user.role").value("FAN"))
                .andReturn();

        JsonNode json = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = json.get("token").asText();

        // Bearer header access
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("virat@example.com"))
                .andExpect(jsonPath("$.role").value("FAN"));

        // HttpOnly cookie access
        mockMvc.perform(get("/api/auth/me")
                        .cookie(new Cookie("krikbuzz_token", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("virat@example.com"));
    }

    @Test
    void loginRejectsInvalidCredentials() throws Exception {
        String body = """
                {"email": "missing@example.com", "password": "wrongpassword"}
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void protectedEndpointRejectsExpiredAndInvalidJwt() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase("admin@krikbuzz.test").orElseThrow();
        String expired = jwtService.generateTokenWithExpiration(UserPrincipal.from(admin), -5_000L);

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fanCannotAccessAdminEndpointsWhileAdminCan() throws Exception {
        String fanSignup = """
                {"name": "Regular Fan", "email": "regular@example.com", "password": "password123"}
                """;
        MvcResult fanResult = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fanSignup))
                .andExpect(status().isCreated())
                .andReturn();
        String fanToken = objectMapper.readTree(fanResult.getResponse().getContentAsString())
                .get("token").asText();

        // FAN forbidden on admin status and simulate endpoints
        mockMvc.perform(get("/api/admin/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken))
                .andExpect(status().isForbidden());

        // Unauthenticated rejected with 401
        mockMvc.perform(post("/api/matches/demo/simulate"))
                .andExpect(status().isUnauthorized());

        // Bootstrapped ADMIN succeeds on /api/admin/status
        String adminLogin = """
                {"email": "admin@krikbuzz.test", "password": "AdminPassword123!"}
                """;
        MvcResult adminResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminLogin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();
        String adminToken = objectMapper.readTree(adminResult.getResponse().getContentAsString())
                .get("token").asText();

        mockMvc.perform(get("/api/admin/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }
}

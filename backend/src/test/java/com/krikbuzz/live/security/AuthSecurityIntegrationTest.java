package com.krikbuzz.live.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.config.AdminProperties;
import com.krikbuzz.live.config.JwtProperties;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.entity.UserRole;
import com.krikbuzz.live.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-it")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class AuthSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private JwtTokenService jwtTokenService;

    @AfterEach
    void cleanup() {
        userRepository.deleteAll();
    }

    @Test
    void signupCreatesFanWithBcryptHashAndIgnoresClientRole() throws Exception {
        String payload = """
                {
                  "email": "  Cricket.Fan@Example.COM ",
                  "password": "strong-password-123",
                  "name": "  Cricket Fan  ",
                  "role": "ADMIN"
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("cricket.fan@example.com"))
                .andExpect(jsonPath("$.user.name").value("Cricket Fan"))
                .andExpect(jsonPath("$.user.role").value("FAN"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        User saved = userRepository.findByEmailIgnoreCase("cricket.fan@example.com").orElseThrow();
        assertThat(saved.getRole()).isEqualTo(UserRole.FAN);
        assertThat(saved.getPasswordHash()).startsWith("$2");
        assertThat(saved.getPasswordHash()).isNotEqualTo("strong-password-123");
        assertThat(passwordEncoder.matches("strong-password-123", saved.getPasswordHash())).isTrue();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = body.get("token").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cricket.fan@example.com"))
                .andExpect(jsonPath("$.role").value("FAN"));
    }

    @Test
    void signupRejectsDuplicateEmailCaseInsensitivelyAndInvalidInputs() throws Exception {
        String first = """
                {"email":"dup@example.com","password":"password-123","name":"First User"}
                """;
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(first))
                .andExpect(status().isCreated());

        String duplicate = """
                {"email":"DUP@Example.com","password":"password-123","name":"Second User"}
                """;
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicate))
                .andExpect(status().isConflict());

        String invalidEmail = """
                {"email":"not-an-email","password":"password-123","name":"Bad Email"}
                """;
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidEmail))
                .andExpect(status().isBadRequest());

        String shortPassword = """
                {"email":"short@example.com","password":"123","name":"Short Pass"}
                """;
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(shortPassword))
                .andExpect(status().isBadRequest());

        String over72BytesPassword = "{\"email\":\"long@example.com\",\"password\":\"" + "a".repeat(73) + "\",\"name\":\"Long Pass\"}";
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(over72BytesPassword))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginHandlesValidInvalidPasswordAndNonexistentAccount() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"login@example.com","password":"valid-password","name":"Login Fan"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"LOGIN@example.com","password":"valid-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("login@example.com"))
                .andExpect(jsonPath("$.user.role").value("FAN"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"login@example.com","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nobody@example.com","password":"valid-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void rejectsMissingExpiredMalformedTamperedAndWrongIssuerTokens() throws Exception {
        User user = userRepository.saveAndFlush(new User(
                UUID.randomUUID(),
                "Token Fan",
                "tokenfan@example.com",
                passwordEncoder.encode("valid-password"),
                UserRole.FAN
        ));

        // Missing token
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // Malformed token
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());

        // Tampered token
        String validToken = jwtTokenService.generateToken(user);
        String tamperedToken = validToken.substring(0, validToken.length() - 4) + "xxxx";
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized());

        // Expired token
        Instant past = Instant.now().minus(2, ChronoUnit.HOURS);
        String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .issuer(jwtProperties.issuer())
                        .issuedAt(past.minus(1, ChronoUnit.HOURS))
                        .expiresAt(past)
                        .subject(user.getId().toString())
                        .build()
        )).getTokenValue();
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());

        // Wrong issuer token
        Instant now = Instant.now();
        String wrongIssuerToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .issuer("evil-issuer")
                        .issuedAt(now)
                        .expiresAt(now.plus(30, ChronoUnit.MINUTES))
                        .subject(user.getId().toString())
                        .build()
        )).getTokenValue();
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + wrongIssuerToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rbacDeniesFanAndAuthorizesAdminOnSimulateRoute() throws Exception {
        User fan = userRepository.saveAndFlush(new User(
                UUID.randomUUID(),
                "Regular Fan",
                "regular@example.com",
                passwordEncoder.encode("valid-password"),
                UserRole.FAN
        ));
        User admin = userRepository.saveAndFlush(new User(
                UUID.randomUUID(),
                "Site Admin",
                "admin@example.com",
                passwordEncoder.encode("admin-password"),
                UserRole.ADMIN
        ));

        String fanToken = jwtTokenService.generateToken(fan);
        String adminToken = jwtTokenService.generateToken(admin);

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + fanToken))
                .andExpect(status().isForbidden());

        // Future endpoint is not implemented yet, so ADMIN passes security (not 401 and not 403)
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().is(allOf(not(401), not(403))));
    }

    @Test
    void adminInitializerIsIdempotentAndNeverPromotesFan() {
        AdminProperties props = new AdminProperties("boss@example.com", "admin-pass-123", "Boss Admin");
        AdminInitializer initializer = new AdminInitializer(props, userRepository, passwordEncoder);

        initializer.run(new DefaultApplicationArguments());
        User created = userRepository.findByEmailIgnoreCase("boss@example.com").orElseThrow();
        assertThat(created.getRole()).isEqualTo(UserRole.ADMIN);

        // Re-run is idempotent
        initializer.run(new DefaultApplicationArguments());
        assertThat(userRepository.count()).isEqualTo(1);

        // Existing FAN must never be promoted
        userRepository.saveAndFlush(new User(
                UUID.randomUUID(),
                "Existing Fan",
                "fanconflict@example.com",
                passwordEncoder.encode("fan-pass-123"),
                UserRole.FAN
        ));
        AdminInitializer conflictInitializer = new AdminInitializer(
                new AdminProperties("fanconflict@example.com", "admin-pass-123", "Conflict"),
                userRepository,
                passwordEncoder
        );
        conflictInitializer.run(new DefaultApplicationArguments());
        User unchanged = userRepository.findByEmailIgnoreCase("fanconflict@example.com").orElseThrow();
        assertThat(unchanged.getRole()).isEqualTo(UserRole.FAN);
    }
}

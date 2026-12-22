package com.krikbuzz.live.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.GeminiClient;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.entity.UserRole;
import com.krikbuzz.live.exception.AiServiceUnavailableException;
import com.krikbuzz.live.repository.ChatMessageRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.security.JwtTokenService;
import com.krikbuzz.live.websocket.MatchWebSocketHub;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("postgres-it")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class ChatModerationIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ChatMessageRepository chatMessageRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtTokenService jwtTokenService;
    @Autowired
    private MatchWebSocketHub hub;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private GeminiClient geminiClient;

    @AfterEach
    void cleanup() {
        hub.resetChannel("demo");
        jdbcTemplate.execute("DELETE FROM chat_messages");
        userRepository.deleteAll();
    }

    private User createFan(String name, String email) {
        return userRepository.saveAndFlush(new User(
                UUID.randomUUID(),
                name,
                email,
                passwordEncoder.encode("password-123"),
                UserRole.FAN
        ));
    }

    @Test
    void validatesAuthInputLengthsMultilingualAndXssText() throws Exception {
        mockMvc.perform(post("/api/matches/demo/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Hello!\"}"))
                .andExpect(status().isUnauthorized());

        User fan = createFan("Tamil Fan", "tamil@example.com");
        String token = jwtTokenService.generateToken(fan);

        mockMvc.perform(post("/api/matches/unknown/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Hello!\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"   \"}"))
                .andExpect(status().isBadRequest());

        String over500 = "{\"text\":\"" + "a".repeat(501) + "\"}";
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(over500))
                .andExpect(status().isBadRequest());

        when(geminiClient.generateStructuredJson(anyString(), anyString(), anyMap()))
                .thenReturn("{\"allowed\":true,\"category\":\"SAFE\",\"reason\":\"Normal cricket cheer\"}");

        // Multilingual Tamil + script tag stored safely as plain text
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"  அருமையான சிக்ஸர்! <script>alert(1)</script>  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Tamil Fan"))
                .andExpect(jsonPath("$.text").value("அருமையான சிக்ஸர்! <script>alert(1)</script>"));

        mockMvc.perform(get("/api/matches/demo/chat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].text").value("அருமையான சிக்ஸர்! <script>alert(1)</script>"));
    }

    @Test
    void enforcesModeration422FailClosed503AndRateLimit429WithWebSocketBroadcast() throws Exception {
        User fan = createFan("Chat Fan", "chatfan@example.com");
        String token = jwtTokenService.generateToken(fan);

        BlockingQueue<String> wsMessages = new LinkedBlockingQueue<>();
        StandardWebSocketClient wsClient = new StandardWebSocketClient();
        WebSocketSession session = wsClient.execute(new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession s, TextMessage message) {
                wsMessages.offer(message.getPayload());
            }
        }, null, URI.create("ws://localhost:" + port + "/ws?matchId=demo&since=0")).get(5, TimeUnit.SECONDS);

        Thread.sleep(150);

        try {
            // 1. Disallowed abusive message -> 422, not persisted, not broadcast
            when(geminiClient.generateStructuredJson(anyString(), anyString(), anyMap()))
                    .thenReturn("{\"allowed\":false,\"category\":\"ABUSE\",\"reason\":\"Abusive language\"}");

            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"abusive message\"}"))
                    .andExpect(status().isUnprocessableEntity());

            assertThat(chatMessageRepository.count()).isZero();
            assertThat(wsMessages.poll(200, TimeUnit.MILLISECONDS)).isNull();

            // 2. Invalid JSON from AI -> 503
            when(geminiClient.generateStructuredJson(anyString(), anyString(), anyMap()))
                    .thenReturn("not-valid-json");

            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Nice shot\"}"))
                    .andExpect(status().isServiceUnavailable());

            // 3. Provider outage -> 503
            doThrow(new AiServiceUnavailableException("Timeout"))
                    .when(geminiClient).generateStructuredJson(anyString(), anyString(), anyMap());

            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Nice shot\"}"))
                    .andExpect(status().isServiceUnavailable());

            // 4. Approved messages (attempts 4 & 5) -> 201 + WebSocket broadcast
            doReturn("{\"allowed\":true,\"category\":\"SAFE\",\"reason\":\"Safe\"}")
                    .when(geminiClient).generateStructuredJson(anyString(), anyString(), anyMap());

            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"What a fantastic six!\"}"))
                    .andExpect(status().isCreated());

            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Great bowling!\"}"))
                    .andExpect(status().isCreated());

            String ws1 = wsMessages.poll(3, TimeUnit.SECONDS);
            String ws2 = wsMessages.poll(3, TimeUnit.SECONDS);
            assertThat(ws1).isNotNull();
            assertThat(ws2).isNotNull();

            JsonNode n1 = objectMapper.readTree(ws1);
            assertThat(n1.get("type").asText()).isEqualTo("chat");
            assertThat(n1.get("text").asText()).isEqualTo("What a fantastic six!");
            assertThat(n1.get("name").asText()).isEqualTo("Chat Fan");

            // 5. 6th attempt within 10s (counting earlier 422/503 attempts!) -> 429 with Retry-After
            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Sixth message\"}"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().exists("Retry-After"));
        } finally {
            if (session.isOpen()) {
                session.close();
            }
        }
    }
}

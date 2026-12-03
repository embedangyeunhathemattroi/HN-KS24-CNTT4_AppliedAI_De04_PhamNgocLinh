package vn.rikkei.jobmatch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AiApiTest {
    static final ObjectMapper json = new ObjectMapper();
    static final AtomicReference<String> answer = new AtomicReference<>("{}");
    static final AtomicReference<String> request = new AtomicReference<>();
    static final AtomicInteger calls = new AtomicInteger();
    static volatile int httpStatus = 200;
    static HttpServer fake;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        fake = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fake.createContext("/chat/completions", exchange -> {
            calls.incrementAndGet();
            request.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String body = json.writeValueAsString(Map.of("choices", List.of(Map.of("message", Map.of("content", answer.get())))));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(httpStatus, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        fake.start();
        registry.add("llm.base-url", () -> "http://127.0.0.1:" + fake.getAddress().getPort());
        registry.add("llm.api-key", () -> "test-key");
        registry.add("llm.model", () -> "fake-model");
    }
    @AfterAll static void stop() { if (fake != null) fake.stop(0); }
    @Autowired MockMvc mvc;

    private String cv() { return "Sinh viên có sáu tháng thực tập Java Spring Boot SQL và đã xây dựng API tuyển dụng."; }

    @Test void cleansFakeLlmAndChecksPrompt() throws Exception {
        httpStatus = 200; calls.set(0);
        answer.set("```json\n{\"skills\":[\" Java \",\"java\",\"SQL\"],\"level\":\"fresher\",\"matches\":[{\"jobId\":99999,\"score\":99,\"reason\":\"fake\"},{\"jobId\":1,\"score\":110.5,\"reason\":\"Java\"},{\"jobId\":1,\"score\":1,\"reason\":\"duplicate\"},{\"jobId\":4,\"score\":80,\"reason\":\"closed\"}]}\n```");
        mvc.perform(post("/api/ai/match").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("cv", cv(), "limit", 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills.length()").value(2))
                .andExpect(jsonPath("$.level").value("FRESHER"))
                .andExpect(jsonPath("$.matches.length()").value(1))
                .andExpect(jsonPath("$.matches[0].jobId").value(1))
                .andExpect(jsonPath("$.matches[0].score").value(100))
                .andExpect(jsonPath("$.model").value("fake-model"));
        assertEquals(1, calls.get());
        JsonNode sent = json.readTree(request.get());
        assertEquals("fake-model", sent.path("model").asText());
        assertEquals("system", sent.path("messages").get(0).path("role").asText());
        assertFalse(sent.path("messages").get(0).path("content").asText().contains(cv()));
        assertTrue(sent.path("messages").get(1).path("content").asText().contains(cv()));
        assertFalse(sent.path("messages").get(1).path("content").asText().contains("Middle DevOps"));
    }

    @Test void badOutputRetriesExactlyOnce() throws Exception {
        httpStatus = 200; calls.set(0); answer.set("not JSON");
        mvc.perform(post("/api/ai/match").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("cv", cv()))))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.error").value("AI_BAD_OUTPUT"));
        assertEquals(2, calls.get());
    }

    @Test void httpFailureAndInvalidCv() throws Exception {
        calls.set(0); httpStatus = 503;
        mvc.perform(post("/api/ai/match").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("cv", cv()))))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.error").value("AI_UNAVAILABLE"));
        assertEquals(1, calls.get());
        mvc.perform(post("/api/ai/match").contentType(MediaType.APPLICATION_JSON)
                .content("{\"cv\":\"short\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
        assertEquals(1, calls.get());
    }
}

package com.example.erp.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Thin client for the Gemini generateContent REST API.
 * The API key is sent in the x-goog-api-key header (not the URL) so it never appears in logs.
 */
@Component
@Slf4j
public class GeminiClient {

    private final WebClient webClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String apiKey;
    private final String model;

    public GeminiClient(WebClient webClient,
                        @Value("${app.gemini-api-key:}") String apiKey,
                        @Value("${app.gemini-model:gemini-2.5-flash}") String model) {
        this.webClient = webClient;
        this.apiKey = apiKey;
        this.model = model;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Sends a prompt and returns the model's text answer, or empty if the call fails or returns nothing.
     */
    public Optional<String> generate(String prompt) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));
        try {
            String json = webClient.post()
                    .uri("https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(20));
            return extractText(json);
        } catch (Exception e) {
            log.warn("Gemini call failed: {}", e.getMessage());
            return Optional.empty();
        }
    }

    Optional<String> extractText(String json) {
        if (json == null) {
            return Optional.empty();
        }
        try {
            JsonNode text = objectMapper.readTree(json)
                    .path("candidates").path(0).path("content").path("parts").path(0).path("text");
            return text.isTextual() && !text.asText().isBlank() ? Optional.of(text.asText().trim()) : Optional.empty();
        } catch (Exception e) {
            log.warn("Could not parse Gemini response: {}", e.getMessage());
            return Optional.empty();
        }
    }
}

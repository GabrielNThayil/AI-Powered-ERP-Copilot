package com.example.erp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Configuration for Gemini API client
 */
@Configuration
public class GeminiConfig {

    @Bean
    public WebClient webClient() {
        // Shared HTTP client; GeminiClient builds the full request URL for the configured model.
        return WebClient.builder().build();
    }
}
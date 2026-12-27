package com.example.subject_competition_management_system.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LlmClientTest {

    private LlmClient llmClient;

    @BeforeEach
    void setUp() {
        llmClient = new LlmClient(new ObjectMapper(), new SimpleMeterRegistry());
        ReflectionTestUtils.setField(llmClient, "enabled", true);
        ReflectionTestUtils.setField(llmClient, "provider", "deepseek");
        ReflectionTestUtils.setField(llmClient, "baseUrl", "https://api.deepseek.com");
        ReflectionTestUtils.setField(llmClient, "apiKey", "");
        ReflectionTestUtils.setField(llmClient, "model", "default-model");
        ReflectionTestUtils.setField(llmClient, "temperature", 0.3);
        ReflectionTestUtils.setField(llmClient, "topP", 0.9);
        ReflectionTestUtils.setField(llmClient, "maxTokens", 800);
        ReflectionTestUtils.setField(llmClient, "maxContextMessages", 8);
        ReflectionTestUtils.setField(llmClient, "fallbackEnabled", true);
    }

    @Test
    void buildPayloadAppliesJsonResponseFormatAndOverridesModelAndTemperature() {
        List<LlmClient.PromptMessage> messages = List.of(
                new LlmClient.PromptMessage("system", "Return JSON"),
                new LlmClient.PromptMessage("user", "Classify this text")
        );

        Map<String, Object> payload = llmClient.buildPayload(
                messages,
                LlmClient.CompletionOptions.json("deepseek-chat", 0.1)
        );

        assertEquals("deepseek-chat", payload.get("model"));
        assertEquals(0.1, payload.get("temperature"));
        assertEquals(Map.of("type", "json_object"), payload.get("response_format"));
        assertEquals(messages, payload.get("messages"));
    }

    @Test
    void buildPayloadUsesConfiguredDefaultsWhenOptionsOmittedOrNull() {
        List<LlmClient.PromptMessage> messages = List.of(
                new LlmClient.PromptMessage("user", "Hello")
        );

        Map<String, Object> defaultPayload = llmClient.buildPayload(messages, LlmClient.CompletionOptions.defaults());
        assertEquals("default-model", defaultPayload.get("model"));
        assertEquals(0.3, defaultPayload.get("temperature"));
        assertEquals(800, defaultPayload.get("max_tokens"));
        assertFalse(defaultPayload.containsKey("response_format"));

        Map<String, Object> nullOptionsPayload = llmClient.buildPayload(messages, null);
        assertEquals("default-model", nullOptionsPayload.get("model"));
        assertEquals(0.3, nullOptionsPayload.get("temperature"));
        assertFalse(nullOptionsPayload.containsKey("response_format"));
    }

    @Test
    void completeWithOptionsFallsBackGracefullyWhenDisabledOrApiKeyMissingOrMessagesEmpty() {
        LlmClient.CompletionResult missingKey = llmClient.complete(
                List.of(new LlmClient.PromptMessage("user", "test")),
                LlmClient.CompletionOptions.json("deepseek-chat", 0.1)
        );
        assertTrue(missingKey.degraded());
        assertNull(missingKey.content());

        LlmClient.CompletionResult emptyMessages = llmClient.complete(
                List.of(),
                LlmClient.CompletionOptions.json("deepseek-chat", 0.1)
        );
        assertTrue(emptyMessages.degraded());
        assertNull(emptyMessages.content());

        ReflectionTestUtils.setField(llmClient, "enabled", false);
        LlmClient.CompletionResult disabled = llmClient.complete(
                List.of(new LlmClient.PromptMessage("user", "test")),
                LlmClient.CompletionOptions.json("deepseek-chat", 0.1)
        );
        assertTrue(disabled.degraded());
        assertNull(disabled.content());
    }
}

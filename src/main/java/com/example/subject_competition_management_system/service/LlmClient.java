package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.ai.AiResponseSource;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final MeterRegistry meterRegistry;

    @Value("${ai.enabled:false}")
    private boolean enabled;

    @Value("${ai.provider:openai-compatible}")
    private String provider;

    @Value("${ai.base-url:}")
    private String baseUrl;

    @Value("${ai.api-key:}")
    private String apiKey;

    @Value("${ai.model:}")
    private String model;

    @Value("${ai.timeout-ms:8000}")
    private long timeoutMs;

    @Value("${ai.max-context-messages:8}")
    private int maxContextMessages;

    @Value("${ai.temperature:0.3}")
    private double temperature;

    @Value("${ai.max-tokens:800}")
    private int maxTokens;

    @Value("${ai.top-p:0.9}")
    private double topP;

    @Value("${ai.frequency-penalty:0.0}")
    private double frequencyPenalty;

    @Value("${ai.presence-penalty:0.0}")
    private double presencePenalty;

    @Value("${ai.fallback-enabled:true}")
    private boolean fallbackEnabled;

    public LlmClient(ObjectMapper objectMapper, MeterRegistry meterRegistry) {
        this.objectMapper = objectMapper;
        this.meterRegistry = meterRegistry;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public CompletionResult complete(List<PromptMessage> messages) {
        return complete(messages, CompletionOptions.defaults());
    }

    public CompletionResult complete(List<PromptMessage> messages, CompletionOptions options) {
        List<PromptMessage> normalizedMessages = normalizeMessages(messages);
        if (normalizedMessages.isEmpty()) {
            return CompletionResult.fallback(buildFallbackWarning("AI 上下文为空"));
        }
        if (!enabled) {
            return CompletionResult.fallback("当前仅启用规则助理");
        }
        CompletionOptions effectiveOptions = options != null ? options : CompletionOptions.defaults();
        String effectiveModel = resolveModel(effectiveOptions);
        if (isBlank(baseUrl) || isBlank(apiKey) || isBlank(effectiveModel)) {
            return CompletionResult.fallback(buildFallbackWarning("模型配置不完整"));
        }

        long startNs = System.nanoTime();
        try {
            Map<String, Object> payload = buildPayload(normalizedMessages, effectiveOptions);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(resolveEndpoint(baseUrl)))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            recordLatency(startNs, response.statusCode());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("AI request failed with status {}", response.statusCode());
                return CompletionResult.fallback(buildFallbackWarning("模型接口返回异常状态 " + response.statusCode()));
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull() || contentNode.asText().isBlank()) {
                return CompletionResult.fallback(buildFallbackWarning("模型返回空内容"));
            }
            meterRegistry.counter("scms.ai.llm.requests", "provider", providerTag(), "result", "success").increment();
            return CompletionResult.success(contentNode.asText().trim(), effectiveModel);
        } catch (Exception ex) {
            recordLatency(startNs, "exception");
            log.warn("AI request error: {}", ex.getMessage());
            meterRegistry.counter("scms.ai.llm.requests", "provider", providerTag(), "result", "error").increment();
            return CompletionResult.fallback(buildFallbackWarning("模型暂时不可用"));
        }
    }

    Map<String, Object> buildPayload(List<PromptMessage> normalizedMessages, CompletionOptions options) {
        CompletionOptions effectiveOptions = options != null ? options : CompletionOptions.defaults();
        Map<String, Object> payload = new HashMap<>();
        payload.put("model", resolveModel(effectiveOptions));
        payload.put("messages", normalizedMessages);
        payload.put("temperature", effectiveOptions.temperature() != null ? effectiveOptions.temperature() : temperature);
        payload.put("top_p", topP);
        int effectiveMaxTokens = effectiveOptions.maxTokens() != null ? effectiveOptions.maxTokens() : maxTokens;
        if (effectiveMaxTokens > 0) {
            payload.put("max_tokens", effectiveMaxTokens);
        }
        payload.put("frequency_penalty", frequencyPenalty);
        payload.put("presence_penalty", presencePenalty);
        if (Boolean.TRUE.equals(effectiveOptions.jsonOutput())) {
            payload.put("response_format", Map.of("type", "json_object"));
        }
        return payload;
    }

    private String resolveModel(CompletionOptions options) {
        if (options != null && !isBlank(options.model())) {
            return options.model().trim();
        }
        return model;
    }

    private String resolveEndpoint(String configuredBaseUrl) {
        String normalized = configuredBaseUrl.trim();
        if (normalized.endsWith("/chat/completions")) {
            return normalized;
        }
        if (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (!normalized.endsWith("/v1")) {
            normalized = normalized + "/v1";
        }
        return normalized + "/chat/completions";
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private List<PromptMessage> normalizeMessages(List<PromptMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return List.of();
        }
        if (maxContextMessages <= 0 || messages.size() <= maxContextMessages) {
            return messages;
        }
        List<PromptMessage> normalized = new ArrayList<>();
        PromptMessage first = messages.get(0);
        int startIndex = Math.max(1, messages.size() - (maxContextMessages - 1));
        normalized.add(first);
        normalized.addAll(messages.subList(startIndex, messages.size()));
        return normalized;
    }

    private String buildFallbackWarning(String reason) {
        if (fallbackEnabled) {
            return reason + "，已切换规则回答";
        }
        return reason + "，已返回基础业务结果";
    }

    private void recordLatency(long startNs, int statusCode) {
        recordLatency(startNs, String.valueOf(statusCode));
    }

    private void recordLatency(long startNs, String outcome) {
        meterRegistry.timer("scms.ai.llm.latency", "provider", providerTag(), "outcome", outcome)
                .record(Duration.ofNanos(System.nanoTime() - startNs));
    }

    private String providerTag() {
        return isBlank(provider) ? "openai-compatible" : provider.trim().toLowerCase(Locale.ROOT);
    }

    public record PromptMessage(String role, String content) {
    }

    public record CompletionOptions(String model, Double temperature, Integer maxTokens, Boolean jsonOutput) {
        public static CompletionOptions defaults() {
            return new CompletionOptions(null, null, null, false);
        }

        public static CompletionOptions json(String model, Double temperature) {
            return new CompletionOptions(model, temperature, null, true);
        }
    }

    public record CompletionResult(String content, AiResponseSource responseSource, boolean degraded, String warning, String modelName) {
        public static CompletionResult success(String content, String modelName) {
            return new CompletionResult(content, AiResponseSource.LLM, false, null, modelName);
        }

        public static CompletionResult fallback(String warning) {
            return new CompletionResult(null, AiResponseSource.FALLBACK, true, warning, null);
        }
    }
}

package com.krikbuzz.live.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.krikbuzz.live.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class GeminiClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(GeminiClient.class);

    private final RestClient restClient;
    private final GeminiProperties properties;

    @Autowired
    public GeminiClient(RestClient.Builder restClientBuilder, GeminiProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = createRestClient(restClientBuilder, requestFactory);
        this.properties = properties;
    }

    GeminiClient(RestClient restClient, GeminiProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    private RestClient createRestClient(
            RestClient.Builder restClientBuilder,
            SimpleClientHttpRequestFactory requestFactory
    ) {
        return restClientBuilder
                .requestFactory(requestFactory)
                .baseUrl("https://generativelanguage.googleapis.com")
                .build();
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public String generateText(String prompt, int maxOutputTokens) {
        return generateText(null, prompt, maxOutputTokens);
    }

    public String generateText(String systemInstruction, String prompt, int maxOutputTokens) {
        if (!isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI service is not configured");
        }

        Map<String, Object> generationConfig = new HashMap<>();
        generationConfig.put("temperature", 0.3);
        generationConfig.put("maxOutputTokens", maxOutputTokens);
        // Disable internal thinking tokens on Gemini 2.5 models so small token caps
        // (e.g., moderation verdicts and one-line commentary) always return text cleanly.
        if (properties.getModel() != null && properties.getModel().startsWith("gemini-2.5")) {
            generationConfig.put("thinkingConfig", Map.of("thinkingBudget", 0));
        }

        Map<String, Object> request = new HashMap<>();
        request.put("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));
        request.put("generationConfig", generationConfig);
        if (systemInstruction != null && !systemInstruction.isBlank()) {
            request.put("systemInstruction", Map.of(
                    "parts", List.of(Map.of("text", systemInstruction))
            ));
        }

        JsonNode response;
        try {
            response = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", properties.getModel())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("x-goog-api-key", properties.getApiKey())
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            LOGGER.warn("Gemini HTTP {} for model {}: {}",
                    exception.getStatusCode().value(),
                    properties.getModel(),
                    summarizeErrorBody(exception.getResponseBodyAsString()));
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI provider request failed");
        } catch (RestClientException exception) {
            LOGGER.warn("Gemini request failed for model {}", properties.getModel(), exception);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI provider request failed");
        }

        JsonNode text = response == null
                ? null
                : response.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        if (text == null || !text.isTextual() || text.asText().isBlank()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI provider returned no usable response");
        }
        return text.asText().trim();
    }

    private String summarizeErrorBody(String body) {
        if (body == null || body.isBlank()) {
            return "(empty)";
        }
        String singleLine = body.replaceAll("\\s+", " ").trim();
        return singleLine.length() > 240 ? singleLine.substring(0, 237) + "..." : singleLine;
    }
}

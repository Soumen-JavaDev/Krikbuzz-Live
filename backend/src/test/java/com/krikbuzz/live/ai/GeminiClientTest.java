package com.krikbuzz.live.ai;

import com.krikbuzz.live.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiClientTest {

    @Test
    void sendsGeminiRequestWithKeyAndReturnsCandidateText() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiProperties properties = new GeminiProperties();
        properties.setApiKey("test-api-key");
        GeminiClient client = new GeminiClient(builder.build(), properties);

        server.expect(requestTo(
                        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
                ))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-api-key"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {
                          "systemInstruction": {"parts": [{"text": "Stay grounded"}]},
                          "contents": [{"parts": [{"text": "Score update"}]}],
                          "generationConfig": {"maxOutputTokens": 30, "temperature": 0.3}
                        }
                        """))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"India are 42 for 2."}]}}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.generateText("Stay grounded", "Score update", 30))
                .isEqualTo("India are 42 for 2.");
        server.verify();
    }

    @Test
    void reportsMissingApiKeyAsServiceUnavailable() {
        GeminiClient client = new GeminiClient(RestClient.builder().build(), new GeminiProperties());

        assertThatThrownBy(() -> client.generateText("Question", 20))
                .isInstanceOf(ApiException.class)
                .hasMessage("AI service is not configured");
    }
}

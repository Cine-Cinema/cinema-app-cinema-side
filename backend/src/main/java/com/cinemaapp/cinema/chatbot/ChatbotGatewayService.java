package com.cinemaapp.cinema.chatbot;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

/**
 * Cinema Spring Boot සිට localhost-only n8n webhook වෙත ආරක්ෂිත HTTP POST ඉල්ලීම්
 * යවන Service පන්තියයි ({@code X-Cine-Chat-Key} secret header භාවිතයෙන්).
 */
@Service
public class ChatbotGatewayService {

    private final RestClient restClient;

    private final String webhookUrl;
    private final String webhookSecret;
    private final ChatbotContextService chatbotContextService;

    public ChatbotGatewayService(
            RestClient.Builder builder,
            @Value("${app.chatbot.webhook-url}") String webhookUrl,
            @Value("${app.chatbot.webhook-secret}") String webhookSecret,
            ChatbotContextService chatbotContextService
    ) {

        this.webhookUrl = webhookUrl;
        this.webhookSecret = webhookSecret;
        this.chatbotContextService = chatbotContextService;

        // Configure timeouts specifically for n8n requests.
        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(30));

        // Build the HTTP client using Spring's configuration.
        this.restClient = builder
                .requestFactory(factory)
                .build();
    }

    public ChatbotController.ChatReply ask(
            String message,
            Long cinemaId
    ) {

        try {

            // Send the validated message to the private n8n webhook.
            Map<?, ?> response = restClient.post()
                    .uri(webhookUrl)
                    .header("X-Cine-Chat-Key", webhookSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "message", message,
                            "context", chatbotContextService.buildManagerContext(cinemaId)
                    ))
                    .retrieve()
                    .body(Map.class);

            // Reject missing or invalid chatbot responses.
            if (response == null ||
                    !(response.get("reply") instanceof String reply) ||
                    reply.isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Chatbot returned an invalid response"
                );
            }

            // Read the intent returned by n8n.
            Object intentValue = response.get("intent");

            String intent = intentValue instanceof String
                    ? (String) intentValue
                    : "unknown";

            // Return a clean response to the frontend.
            return new ChatbotController.ChatReply(reply, intent);

        } catch (RestClientException exception) {

            // Do not expose internal URLs, secrets, or stack traces.
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Chatbot is temporarily unavailable"
            );
        }
    }
}
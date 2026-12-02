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
import java.util.Set;
import java.util.List;
/**
 * Service that sends secure HTTP POST requests from Cinema Spring Boot to the
 * localhost-only n8n webhook using the {@code X-Cine-Chat-Key} secret header.
 */
@Service
public class ChatbotGatewayService {

    private final RestClient restClient;

    private final String webhookUrl;
    private final String webhookSecret;
    private final ChatbotContextService chatbotContextService;

    private static final int MAX_REPLY_LENGTH = 4000;
    /**
     * Navigation actions allowed to be sent to the React frontend.
     *
     * If n8n returns an unknown action, it is not sent to the frontend.
     */
    private static final Set<String> ALLOWED_ACTIONS = Set.of(
            "OPEN_DASHBOARD",
            "OPEN_MOVIES",
            "OPEN_SHOWTIMES",
            "OPEN_SEATS",
            "OPEN_RESERVATIONS",
            "OPEN_PROFILE"
    );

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

    /**
     * For message-only calls without chat history.
     */
    public ChatbotController.ChatReply ask(
            String message,
            Long cinemaId
    ) {
        return ask(
                message,
                cinemaId,
                List.of()
        );
    }

    public ChatbotController.ChatReply ask(
            String message,
            Long cinemaId,
            List<ChatbotController.ChatTurn> history
    ) {

        try {

            // Send the validated message to the private n8n webhook.
            Map<?, ?> response = restClient.post()
                    .uri(webhookUrl)
                    .header("X-Cine-Chat-Key", webhookSecret)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            // Current question from the manager.
                            "message", message,

                            // Previous conversation messages.
                            "history", history,

                            // Latest verified information from PostgreSQL.
                            "context",
                            chatbotContextService.buildManagerContext(cinemaId)
                    ))
                    .retrieve()
                    .body(Map.class);

            // Reject missing or invalid chatbot responses.
            // 1. Validate response body and reply type.
            if (response == null ||
                    !(response.get("reply") instanceof String reply)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Chatbot returned an invalid response"
                );
            }

// 2. Remove unnecessary whitespace.
            String cleanReply = reply.trim();

// 3. Reject empty or excessively long replies.
            if (cleanReply.isEmpty() ||
                    cleanReply.length() > MAX_REPLY_LENGTH) {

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

            // Read actionId from the n8n response.
            Object actionValue = response.get("actionId");

            // Accept only allowed navigation actions.
            String actionId = null;

            if (actionValue instanceof String requestedAction
                    && ALLOWED_ACTIONS.contains(requestedAction)) {

                actionId = requestedAction;
            }

            // Return a clean response to the frontend.
            return new ChatbotController.ChatReply(
                    cleanReply,
                    intent,
                    actionId
            );

        } catch (RestClientException exception) {

            // Do not expose internal URLs, secrets, or stack traces.
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Chatbot is temporarily unavailable"
            );
        }
    }
}
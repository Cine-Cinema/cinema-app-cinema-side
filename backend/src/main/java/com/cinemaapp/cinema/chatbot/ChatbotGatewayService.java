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
 * Cinema Spring Boot සිට localhost-only n8n webhook වෙත ආරක්ෂිත HTTP POST ඉල්ලීම්
 * යවන Service පන්තියයි ({@code X-Cine-Chat-Key} secret header භාවිතයෙන්).
 */
@Service
public class ChatbotGatewayService {

    private final RestClient restClient;

    private final String webhookUrl;
    private final String webhookSecret;
    private final ChatbotContextService chatbotContextService;

    private static final int MAX_REPLY_LENGTH = 4000;
    /**
     * React frontend එකට යැවීමට අවසර ඇති navigation actions.
     *
     * n8n එකෙන් unexpected action එකක් ආවොත්
     * එය frontend වෙත forward නොකරයි.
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
     * History නැති message-only calls සඳහා.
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
                            // Manager දැන් අසන ප්‍රශ්නය.
                            "message", message,

                            // කලින් conversation messages.
                            "history", history,

                            // PostgreSQL වෙතින් ලබාගන්නා
                            // latest verified information.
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

            // n8n response එකෙන් actionId ලබාගන්නවා.
            Object actionValue = response.get("actionId");

// අවසර ඇති navigation action එකක් නම් පමණක් පිළිගන්නවා.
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
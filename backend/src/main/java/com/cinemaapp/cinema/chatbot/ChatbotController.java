package com.cinemaapp.cinema.chatbot;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.List;

/**
 * REST controller that sends signed-in Manager AI chatbot messages to the n8n gateway.
 *
 * <p>Safety limit: the chatbot cannot write to PostgreSQL and messages must be 1 to 300 characters.
 */
@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

    private final ChatbotGatewayService chatbotService;
    private final ChatbotRateLimiter rateLimiter;

    // Spring injects the service through the constructor.
    public ChatbotController(
            ChatbotGatewayService chatbotService,
            ChatbotRateLimiter rateLimiter
    ) {

        this.chatbotService = chatbotService;
        this.rateLimiter = rateLimiter;
    }

    /**
     * Receives a chatbot message from the signed-in Cinema Manager.
     *
     * Uses the cinemaId from JWT login so it loads the right Cinema Profile.
     */
    @PostMapping("/message")
    public ChatReply sendMessage(
            @AuthenticationPrincipal Long cinemaId,
            @RequestBody ChatRequest request
    ) {

        // 1. Check that the manager is signed in.
        if (cinemaId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Cinema authentication required"
            );
        }

        // 2. Check that the user message is valid.
        if (request == null ||
                request.message() == null ||
                request.message().isBlank() ||
                request.message().length() > 300) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message must contain 1 to 300 characters"
            );
        }

        // 3. Validate past chat messages before sending the message and cinemaId
        //    to ChatbotGatewayService.
        List<ChatTurn> history =
                validateHistory(request.history());

        // Check the request limit for this cinema account.
        if (!rateLimiter.tryAcquire(cinemaId)) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "AI request limit reached. Please try again shortly."
            );
        }

        // Send the current message and validated history to the gateway service.
        return chatbotService.ask(
                request.message().trim(),
                cinemaId,
                history
        );
    }

    /**
     * Validates the chat history sent from the frontend.
     *
     * Never trusts client data blindly; checks it again on the backend.
     */
    private List<ChatTurn> validateHistory(
            List<ChatTurn> history
    ) {

        // Use an empty list if an older client sends no history.
        if (history == null) {
            return List.of();
        }

        // Stop clients from sending too many messages to the AI.
        if (history.size() > 8) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Chat history cannot exceed 8 messages"
            );
        }

        // Check every message in the chat history.
        for (ChatTurn turn : history) {

            if (turn == null ||
                    turn.role() == null ||
                    turn.content() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid chat history entry"
                );
            }

            // Allowed roles: user, assistant.
            if (!turn.role().equals("user") &&
                    !turn.role().equals("assistant") && !turn.role().equals("manager"))
            {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid chat history role"
                );
            }

            // Reject empty or overly long messages.
            if (turn.content().isBlank() ||
                    turn.content().length() > 1000) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid chat history content"
                );
            }
        }

        return List.copyOf(history);
    }

    // JSON request structure.
    /**
     * Manager chatbot request.
     *
     * message - Current question being asked.
     * history - Earlier conversation messages.
     */
    public record ChatRequest(
            String message,
            List<ChatTurn> history
    ) {

        /**
         * Kept for older message-only requests and Java tests.
         */
        public ChatRequest(String message) {
            this(message, List.of());
        }
    }

    /**
     * One message in the conversation history.
     *
     * role:
     *   user      - Message sent by the manager.
     *   assistant - Reply given by the AI.
     *
     * content:
     *   Actual text of the message.
     */
    public record ChatTurn(
            String role,
            String content
    ) {}

    // JSON response structure.
    /**
     * Reply sent from the n8n AI chatbot back to the React frontend.
     *
     * reply    - Text answer from the AI.
     * intent   - Category of the manager's question.
     * actionId - Optional action for frontend navigation.
     */
    public record ChatReply(
            String reply,
            String intent,
            String actionId
    ) {
        // Kept for existing two-argument calls and tests.
        public ChatReply(String reply, String intent) {
            this(reply, intent, null);
        }
    }
}
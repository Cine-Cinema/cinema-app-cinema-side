package com.cinemaapp.cinema.chatbot;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.List;

/**
 * Authenticated Manager AI chatbot පණිවිඩ n8n gateway වෙත යොමු කරන REST Controller එකයි.
 *
 * <p>ආරක්ෂක සීමාව: Chatbot හට PostgreSQL write access නොමැති අතර 1–300 අකුරු සීමාව පරීක්ෂා කරයි.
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
     * Authenticated Cinema Managerගෙන් chatbot message ලබාගනී.
     *
     * JWT authentication එකෙන් ලැබෙන cinemaId එක භාවිත කර
     * නිවැරදි Cinema Profile information ලබාගැනීමට ඉඩ සලසයි.
     */
    @PostMapping("/message")
    public ChatReply sendMessage(
            @AuthenticationPrincipal Long cinemaId,
            @RequestBody ChatRequest request
    ) {

        // 1. Authenticated cinema account එක verify කරනවා.
        if (cinemaId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Cinema authentication required"
            );
        }

        // 2. User message එක validate කරනවා.
        if (request == null ||
                request.message() == null ||
                request.message().isBlank() ||
                request.message().length() > 300) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message must contain 1 to 300 characters"
            );
        }

        // 3. Message එක සහ authenticated cinemaId එක
        //    ChatbotGatewayService වෙත යවනවා.
        // කලින් conversation messages validate කරනවා.
        List<ChatTurn> history =
                validateHistory(request.history());

        // Authenticated cinema account එක සඳහා
// request limit එක පරීක්ෂා කරනවා.
        if (!rateLimiter.tryAcquire(cinemaId)) {

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "AI request limit reached. Please try again shortly."
            );
        }

// Current message සහ validated history
// gateway service එකට යවනවා.
        return chatbotService.ask(
                request.message().trim(),
                cinemaId,
                history
        );
    }

    /**
     * Frontend එකෙන් එවන conversation history validate කරයි.
     *
     * Client-side data විශ්වාස නොකර,
     * backend එකේදී නැවත validation සිදු කරයි.
     */
    private List<ChatTurn> validateHistory(
            List<ChatTurn> history
    ) {

        // පරණ clients history නොයවන විට
        // empty list එකක් භාවිත කරනවා.
        if (history == null) {
            return List.of();
        }

        // AI වෙත අසීමිත messages යැවීම වළක්වනවා.
        if (history.size() > 8) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Chat history cannot exceed 8 messages"
            );
        }

        // සෑම historical message එකක්ම validate කරනවා.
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
                    !turn.role().equals("assistant")) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid chat history role"
                );
            }

            // Empty සහ excessively long messages reject කරනවා.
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
     * Manager chatbot request එක.
     *
     * message - දැන් අසන ප්‍රශ්නය.
     * history - කලින් conversation messages.
     */
    public record ChatRequest(
            String message,
            List<ChatTurn> history
    ) {

        /**
         * කලින් තිබුණු message-only request
         * සහ Java test code සමඟ compatibility සඳහා.
         */
        public ChatRequest(String message) {
            this(message, List.of());
        }
    }

    /**
     * Conversation history එකේ එක් message එකක්.
     *
     * role:
     *   user      - Manager එවූ message එක.
     *   assistant - AI ලබාදුන් පිළිතුර.
     *
     * content:
     *   Message එකේ actual text.
     */
    public record ChatTurn(
            String role,
            String content
    ) {}

    // JSON response structure.
    /**
     * n8n AI chatbot එකෙන් React frontend වෙත යවන පිළිතුර.
     *
     * reply    - AI විසින් ලබාදුන් text answer එක.
     * intent   - Managerගේ ප්‍රශ්නයේ category එක.
     * actionId - Frontend navigation සඳහා optional action එක.
     */
    public record ChatReply(
            String reply,
            String intent,
            String actionId
    ) {
        // Existing two-argument calls/tests සමඟ compatibility සඳහා.
        public ChatReply(String reply, String intent) {
            this(reply, intent, null);
        }
    }
}
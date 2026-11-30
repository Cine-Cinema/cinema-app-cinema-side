package com.cinemaapp.cinema.chatbot;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * Authenticated Manager AI chatbot පණිවිඩ n8n gateway වෙත යොමු කරන REST Controller එකයි.
 *
 * <p>ආරක්ෂක සීමාව: Chatbot හට PostgreSQL write access නොමැති අතර 1–300 අකුරු සීමාව පරීක්ෂා කරයි.
 */
@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

    private final ChatbotGatewayService chatbotService;

    // Spring injects the service through the constructor.
    public ChatbotController(ChatbotGatewayService chatbotService) {
        this.chatbotService = chatbotService;
    }

    // Receives chatbot messages from the Cinema frontend.
    @PostMapping("/message")
    public ChatReply sendMessage(@RequestBody ChatRequest request) {

        // Reject missing, empty, or excessively long messages.
        if (request == null ||
                request.message() == null ||
                request.message().isBlank() ||
                request.message().length() > 300) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message must contain 1 to 300 characters"
            );
        }

        // Let the service communicate with n8n.
        return chatbotService.ask(request.message().trim());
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
        return chatbotService.ask(
                request.message().trim(),
                cinemaId
        );
    }

    // JSON request structure.
    public record ChatRequest(String message) {}

    // JSON response structure.
    public record ChatReply(String reply, String intent) {}
}
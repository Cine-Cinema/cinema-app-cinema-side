package com.cinemaapp.cinema.chatbot;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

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

    // JSON request structure.
    public record ChatRequest(String message) {}

    // JSON response structure.
    public record ChatReply(String reply, String intent) {}
}
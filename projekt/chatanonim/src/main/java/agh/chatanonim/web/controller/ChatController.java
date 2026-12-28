package agh.chatanonim.web.controller;

import agh.chatanonim.model.Message;
import agh.chatanonim.service.ChatService;

import agh.chatanonim.web.dto.request.SendMessageRequest;
import agh.chatanonim.web.dto.response.MessageResponse;
import agh.chatanonim.security.BearerTokenExtractor;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/meetings/{meetingId}/messages")
public class ChatController {

    private final ChatService chatService;

    // Konstruktor
    public ChatController(ChatService chatService) {

        this.chatService = chatService;
    }

    // Wyslanie anonimowego pytania
    @PostMapping
    public ResponseEntity<MessageResponse> sendQuestion(
            @PathVariable("meetingId") UUID meetingId,
            @RequestHeader(
                    value = HttpHeaders.AUTHORIZATION,
                    required = false
            ) String authorization,
            @Valid @RequestBody SendMessageRequest request) {

        String token = BearerTokenExtractor.extract(authorization);

        Message message = chatService.sendQuestion(
                meetingId,
                token,
                request.text()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(MessageResponse.from(message));
    }

    // Pobranie historii czatu przez uczestnika
    @GetMapping
    public ResponseEntity<List<MessageResponse>> getMessages(
            @PathVariable("meetingId") UUID meetingId,
            @RequestHeader(
                    value = HttpHeaders.AUTHORIZATION,
                    required = false
            ) String authorization) {

        String token = BearerTokenExtractor.extract(authorization);

        List<MessageResponse> messages = chatService
                .getMessagesForParticipant(meetingId, token)
                .stream()
                .map(MessageResponse::from)
                .toList();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(messages);
    }
}
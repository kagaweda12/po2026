package agh.chatanonim.web.controller;

import agh.chatanonim.model.Message;
import agh.chatanonim.security.HostPrincipal;
import agh.chatanonim.service.ChatService;

import agh.chatanonim.web.dto.request.SendMessageRequest;
import agh.chatanonim.web.dto.response.MessageResponse;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/host/meetings/{meetingId}/messages")
public class HostChatController {

    private final ChatService chatService;

    // Konstruktor
    public HostChatController(ChatService chatService) {

        this.chatService = chatService;
    }

    // Pobranie historii czatu przez prowadzacego
    @GetMapping
    public ResponseEntity<List<MessageResponse>> getMessages(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        List<MessageResponse> messages = chatService
                .getMessagesForHost(meetingId, hostId)
                .stream()
                .map(MessageResponse::from)
                .toList();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(messages);
    }

    // Wyslanie ogolnej wiadomosci prowadzacego
    @PostMapping
    public ResponseEntity<MessageResponse> sendHostMessage(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal,
            @Valid @RequestBody SendMessageRequest request) {

        UUID hostId = getHostId(principal);

        Message message = chatService.sendHostMessage(
                meetingId,
                hostId,
                request.text()
        );

        return createResponse(message);
    }

    // Odpowiedz prowadzacego na pytanie uczestnika
    @PostMapping("/{questionId}/reply")
    public ResponseEntity<MessageResponse> replyToQuestion(
            @PathVariable("meetingId") UUID meetingId,
            @PathVariable("questionId") UUID questionId,
            @AuthenticationPrincipal HostPrincipal principal,
            @Valid @RequestBody SendMessageRequest request) {

        UUID hostId = getHostId(principal);

        Message message = chatService.replyToQuestion(
                meetingId,
                hostId,
                questionId,
                request.text()
        );

        return createResponse(message);
    }

    // Przygotowanie odpowiedzi API
    private ResponseEntity<MessageResponse> createResponse(
            Message message) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(MessageResponse.from(message));
    }

    // Pobranie identyfikatora zalogowanego prowadzacego
    private UUID getHostId(HostPrincipal principal) {

        if (principal == null || principal.getHostId() == null) {

            throw new SecurityException(
                    "Brak uprawnien prowadzacego"
            );
        }

        return principal.getHostId();
    }
}
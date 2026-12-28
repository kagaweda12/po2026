package agh.chatanonim.web.controller;

import agh.chatanonim.security.HostPrincipal;
import agh.chatanonim.service.AnonymousParticipantService;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/host/meetings/{meetingId}/participants")
public class HostParticipantController {

    private final AnonymousParticipantService participantService;

    // Konstruktor
    public HostParticipantController(
            AnonymousParticipantService participantService) {

        this.participantService = participantService;
    }

    // Reczne blokowanie anonimowego uczestnika
    @PostMapping("/{anonymousId}/block")
    public ResponseEntity<Void> blockParticipant(
            @PathVariable("meetingId") UUID meetingId,
            @PathVariable("anonymousId") int anonymousId,
            @AuthenticationPrincipal HostPrincipal principal) {

        // Sprawdzenie tozsamosci prowadzacego
        if (principal == null || principal.getHostId() == null) {

            throw new SecurityException(
                    "Brak uprawnien prowadzacego"
            );
        }

        // Zablokowanie uczestnika
        participantService.blockParticipant(
                meetingId,
                anonymousId,
                principal.getHostId()
        );

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
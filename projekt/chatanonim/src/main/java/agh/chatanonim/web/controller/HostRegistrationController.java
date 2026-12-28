package agh.chatanonim.web.controller;

import agh.chatanonim.security.HostPrincipal;
import agh.chatanonim.service.RegistrationService;

import agh.chatanonim.web.dto.response.HostRegistrationResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/host/meetings/{meetingId}/registrations")
public class HostRegistrationController {

    private final RegistrationService registrationService;

    // Konstruktor
    public HostRegistrationController(
            RegistrationService registrationService) {

        this.registrationService = registrationService;
    }

    // Pobranie listy zgloszen
    @GetMapping
    public ResponseEntity<List<HostRegistrationResponse>> getRegistrations(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        List<HostRegistrationResponse> registrations =
                registrationService
                        .getRegistrations(meetingId, hostId)
                        .stream()
                        .map(HostRegistrationResponse::from)
                        .toList();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(registrations);
    }

    // Akceptacja zgloszenia
    @PostMapping("/{registrationId}/accept")
    public ResponseEntity<Void> acceptRegistration(
            @PathVariable("meetingId") UUID meetingId,
            @PathVariable("registrationId") UUID registrationId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        registrationService.acceptRegistration(
                meetingId,
                registrationId,
                hostId
        );

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    // Odrzucenie zgloszenia
    @PostMapping("/{registrationId}/reject")
    public ResponseEntity<Void> rejectRegistration(
            @PathVariable("meetingId") UUID meetingId,
            @PathVariable("registrationId") UUID registrationId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        registrationService.rejectRegistration(
                meetingId,
                registrationId,
                hostId
        );

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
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
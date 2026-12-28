package agh.chatanonim.web.controller;

import agh.chatanonim.service.DuplicateRegistrationException;
import agh.chatanonim.service.RegistrationService;

import agh.chatanonim.web.dto.request.RegistrationRequest;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/meetings/{meetingId}/registrations")
public class RegistrationController {

    private final RegistrationService registrationService;

    // Konstruktor
    public RegistrationController(
            RegistrationService registrationService) {

        this.registrationService = registrationService;
    }

    // Publiczna rejestracja uczestnika
    @PostMapping
    public ResponseEntity<Void> register(
            @PathVariable("meetingId") UUID meetingId,
            @Valid @RequestBody RegistrationRequest request) {

        try {

            registrationService.register(
                    meetingId,
                    request.email()
            );

        } catch (DuplicateRegistrationException ignored) {

            // Identyczna odpowiedz dla ponownego zgloszenia
            // Ochrona informacji o zarejestrowanych osobach
        }

        return ResponseEntity.accepted()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
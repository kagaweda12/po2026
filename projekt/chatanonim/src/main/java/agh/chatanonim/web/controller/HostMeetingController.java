package agh.chatanonim.web.controller;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.security.HostPrincipal;
import agh.chatanonim.service.MeetingService;
import agh.chatanonim.service.MeetingStartService;

import agh.chatanonim.web.dto.request.CreateMeetingRequest;
import agh.chatanonim.web.dto.response.MeetingResponse;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/host/meetings")
public class HostMeetingController {

    private final MeetingService meetingService;
    private final MeetingStartService meetingStartService;

    // Konstruktor
    public HostMeetingController(
            MeetingService meetingService,
            MeetingStartService meetingStartService) {

        this.meetingService = meetingService;
        this.meetingStartService = meetingStartService;
    }

    // Utworzenie nowego spotkania
    @PostMapping
    public ResponseEntity<MeetingResponse> createMeeting(
            @AuthenticationPrincipal HostPrincipal principal,
            @Valid @RequestBody CreateMeetingRequest request) {

        UUID hostId = getHostId(principal);

        Meeting meeting = meetingService.createMeeting(
                request.name(),
                hostId
        );

        URI location = URI.create(
                "/api/host/meetings/" + meeting.getId()
        );

        return ResponseEntity.created(location)
                .cacheControl(CacheControl.noStore())
                .body(MeetingResponse.from(meeting));
    }

    // Pobranie wszystkich wlasnych spotkan
    @GetMapping
    public ResponseEntity<List<MeetingResponse>> getMeetings(
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        List<MeetingResponse> meetings = meetingService
                .getMeetingsByHostId(hostId)
                .stream()
                .map(MeetingResponse::from)
                .toList();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(meetings);
    }

    // Pobranie szczegolow wlasnego spotkania
    @GetMapping("/{meetingId}")
    public ResponseEntity<MeetingResponse> getMeeting(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        Meeting meeting = meetingService.getMeetingForHost(
                meetingId,
                hostId
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(MeetingResponse.from(meeting));
    }

    // Uruchomienie spotkania przez prowadzacego
    @PostMapping("/{meetingId}/start")
    public ResponseEntity<Void> startMeeting(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        // Uruchomienie spotkania i przygotowanie uczestnikow
        meetingStartService.startMeeting(
                meetingId,
                hostId
        );

        // Brak danych uczestnikow w odpowiedzi
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    // Zakonczenie czatu i uruchomienie ankiet
    @PostMapping("/{meetingId}/end-chat")
    public ResponseEntity<Void> endChat(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        // Zmiana statusu spotkania i utworzenie ankiet
        meetingService.endChat(
                meetingId,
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
package agh.chatanonim.web.controller;

import agh.chatanonim.security.HostPrincipal;
import agh.chatanonim.service.SurveyService;
import agh.chatanonim.web.dto.response.SurveyProgressResponse;
import agh.chatanonim.web.dto.response.SurveyResultsResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

// Obsluga ankiet przez prowadzacego
@RestController
@RequestMapping("/api/host/meetings/{meetingId}")
public class HostSurveyController {

    private final SurveyService surveyService;

    public HostSurveyController(SurveyService surveyService) {
        this.surveyService = surveyService;
    }

    // Pobranie postepu wypelniania ankiet
    @GetMapping("/survey/progress")
    public ResponseEntity<SurveyProgressResponse> getSurveyProgress(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        SurveyProgressResponse progress =
                surveyService.getSurveyProgress(
                        meetingId, hostId
                );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(progress);
    }

    // Pobranie zbiorczych wynikow ankiety
    @GetMapping("/survey/results")
    public ResponseEntity<SurveyResultsResponse> getSurveyResults(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        SurveyResultsResponse results =
                surveyService.getSurveyResults(
                        meetingId, hostId
                );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(results);
    }

    // Zakonczenie spotkania przez prowadzacego
    @PostMapping("/finish")
    public ResponseEntity<Void> finishMeeting(
            @PathVariable("meetingId") UUID meetingId,
            @AuthenticationPrincipal HostPrincipal principal) {

        UUID hostId = getHostId(principal);

        surveyService.finishMeeting(meetingId, hostId);

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    // Pobranie identyfikatora zalogowanego prowadzacego
    private UUID getHostId(HostPrincipal principal) {

        if (principal == null) {

            throw new SecurityException(
                    "Brak dostepu do spotkania"
            );
        }

        return principal.getHostId();
    }
}
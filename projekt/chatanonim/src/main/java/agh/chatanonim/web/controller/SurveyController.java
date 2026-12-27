package agh.chatanonim.web.controller;

import agh.chatanonim.model.Survey;
import agh.chatanonim.service.SurveyService;

import agh.chatanonim.web.dto.request.SubmitSurveyRequest;
import agh.chatanonim.web.dto.response.SurveyResponse;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

// Endpointy REST API ankiet uczestnika
@RestController
@RequestMapping("/api/meetings/{meetingId}/survey")
public class SurveyController {

    private final SurveyService surveyService;

    // Konstruktor
    public SurveyController(SurveyService surveyService) {
        this.surveyService = surveyService;
    }

    // Pobranie wlasnej ankiety
    @GetMapping
    public ResponseEntity<SurveyResponse> getSurvey(

            @PathVariable("meetingId")
            UUID meetingId,

            @RequestHeader(
                    value = HttpHeaders.AUTHORIZATION,
                    required = false
            )
            String authorization) {

        String token = extractToken(authorization);

        Survey survey = surveyService.getSurvey(
                meetingId,
                token
        );

        return createResponse(survey);
    }

    // Wyslanie odpowiedzi na ankiete
    @PostMapping("/submit")
    public ResponseEntity<SurveyResponse> submitSurvey(

            @PathVariable("meetingId")
            UUID meetingId,

            @RequestHeader(
                    value = HttpHeaders.AUTHORIZATION,
                    required = false
            )
            String authorization,

            @Valid @RequestBody
            SubmitSurveyRequest request) {

        String token = extractToken(authorization);

        Survey survey = surveyService.submitSurvey(
                meetingId,
                token,
                request.score(),
                request.comment()
        );

        return createResponse(survey);
    }

    // Pominiecie ankiety
    @PostMapping("/skip")
    public ResponseEntity<SurveyResponse> skipSurvey(

            @PathVariable("meetingId")
            UUID meetingId,

            @RequestHeader(
                    value = HttpHeaders.AUTHORIZATION,
                    required = false
            )
            String authorization) {

        String token = extractToken(authorization);

        Survey survey = surveyService.skipSurvey(
                meetingId,
                token
        );

        return createResponse(survey);
    }

    // Pobranie tokenu z naglowka Authorization
    private String extractToken(String authorization) {

        if (authorization == null
                || !authorization.regionMatches(
                true, 0, "Bearer ", 0, 7
        )) {

            throw new SecurityException(
                    "Brak dostepu do ankiety"
            );
        }

        String token = authorization.substring(7);

        if (token.isBlank()) {

            throw new SecurityException(
                    "Brak dostepu do ankiety"
            );
        }

        return token;
    }

    // Przygotowanie odpowiedzi bez zapisywania w pamieci cache
    private ResponseEntity<SurveyResponse> createResponse(
            Survey survey) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(SurveyResponse.from(survey));
    }
}
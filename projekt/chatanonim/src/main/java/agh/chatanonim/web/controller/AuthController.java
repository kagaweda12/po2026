package agh.chatanonim.web.controller;

import agh.chatanonim.web.dto.response.CsrfTokenResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import org.springframework.security.web.csrf.CsrfToken;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import agh.chatanonim.security.HostPrincipal;
import agh.chatanonim.web.dto.response.HostIdentityResponse;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    // Pobranie tokenu CSRF
    @GetMapping("/csrf")
    public ResponseEntity<CsrfTokenResponse> getCsrfToken(
            CsrfToken csrfToken) {

        CsrfTokenResponse response = new CsrfTokenResponse(
                csrfToken.getHeaderName(),
                csrfToken.getToken()
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }
    // Pobranie tozsamosci zalogowanego prowadzacego
    @GetMapping("/me")
    public ResponseEntity<HostIdentityResponse> getCurrentHost(
            @AuthenticationPrincipal HostPrincipal principal) {

        // Zabezpieczenie przed brakiem tozsamosci
        if (principal == null) {
            return ResponseEntity.status(401).build();
        }

        HostIdentityResponse response =
                new HostIdentityResponse(
                        principal.getUsername()
                );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }
}
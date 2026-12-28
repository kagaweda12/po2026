package agh.chatanonim.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import agh.chatanonim.websocket.ChatHandshakeInterceptor;
import agh.chatanonim.websocket.ChatSessionRegistry;
import agh.chatanonim.websocket.ChatWebSocketSender;
import agh.chatanonim.websocket.HostSocketBinding;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.SessionManagementConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Zabezpieczenia anonimowych uczestnikow
    @Bean
    @Order(1)
    public SecurityFilterChain participantSecurityFilterChain(
            HttpSecurity http) throws Exception {

        var matcher = PathPatternRequestMatcher.withDefaults();

        // Publiczna rejestracja i operacje uczestnikow
        http.securityMatcher(
                new OrRequestMatcher(

                        // Rejestracja uczestnika
                        matcher.matcher(
                                HttpMethod.POST,
                                "/api/meetings/{meetingId}/registrations"
                        ),

                        // Wyslanie anonimowego pytania
                        matcher.matcher(
                                HttpMethod.POST,
                                "/api/meetings/{meetingId}/messages"
                        ),

                        // Pobranie historii czatu
                        matcher.matcher(
                                HttpMethod.GET,
                                "/api/meetings/{meetingId}/messages"
                        ),

                        // Pobranie ankiety
                        matcher.matcher(
                                HttpMethod.GET,
                                "/api/meetings/{meetingId}/survey"
                        ),

                        // Wypelnienie ankiety
                        matcher.matcher(
                                HttpMethod.POST,
                                "/api/meetings/{meetingId}/survey/submit"
                        ),

                        // Pominiecie ankiety
                        matcher.matcher(
                                HttpMethod.POST,
                                "/api/meetings/{meetingId}/survey/skip"
                        ),

                        // Polaczenie WebSocket uczestnika
                        matcher.matcher(
                                HttpMethod.GET,
                                ChatHandshakeInterceptor.PARTICIPANT_PATH
                        )
                )
        );

        // Brak korzystania z sesji prowadzacego
        http.sessionManagement(session ->
                session.sessionCreationPolicy(
                        SessionCreationPolicy.STATELESS
                )
        );

        // Publiczna rejestracja i bezstanowe operacje uczestnikow
        http.csrf(AbstractHttpConfigurer::disable);

        // Weryfikacja tokenu w kontrolerze i serwisie
        http.authorizeHttpRequests(auth ->
                auth.anyRequest().permitAll()
        );

        // Wylaczenie domyslnych metod logowania
        http.formLogin(AbstractHttpConfigurer::disable);
        http.httpBasic(AbstractHttpConfigurer::disable);
        http.logout(AbstractHttpConfigurer::disable);

        // Brak zapamietywania zadan
        http.requestCache(AbstractHttpConfigurer::disable);

        return http.build();
    }

    // Zabezpieczenia prowadzacego i pozostalych endpointow
    @Bean
    @Order(2)
    public SecurityFilterChain hostSecurityFilterChain(
            HttpSecurity http,
            ChatSessionRegistry sessionRegistry,
            ChatWebSocketSender sender) throws Exception {

        // Konfiguracja sesji prowadzacego
        http.sessionManagement(session -> session

                // Tworzenie sesji w razie potrzeby
                .sessionCreationPolicy(
                        SessionCreationPolicy.IF_REQUIRED
                )

                // Zmiana identyfikatora sesji po zalogowaniu
                .sessionFixation(SessionManagementConfigurer.SessionFixationConfigurer::changeSessionId
                )
        );

        // Ochrona CSRF pozostaje wlaczona domyslnie

        // Reguly dostepu
        http.authorizeHttpRequests(auth -> auth

                // Pobranie tokenu CSRF
                .requestMatchers(HttpMethod.GET, "/api/auth/csrf")
                .permitAll()

                // Logowanie prowadzacego
                .requestMatchers(HttpMethod.POST, "/api/auth/login")
                .permitAll()

                // Tozsamosc zalogowanego prowadzacego
                .requestMatchers(HttpMethod.GET, "/api/auth/me")
                .hasRole("HOST")

                // Endpointy prowadzacego
                .requestMatchers("/api/host/**")
                .hasRole("HOST")

                // Polaczenie WebSocket prowadzacego
                .requestMatchers(
                        HttpMethod.GET,
                        ChatHandshakeInterceptor.HOST_PATH
                )
                .hasRole("HOST")

                // Blokowanie pozostalych zadan
                .anyRequest().denyAll()
        );

        // Logowanie prowadzacego
        http.formLogin(form -> form

                // Wlasny adres logowania
                .loginPage("/api/auth/login")
                .loginProcessingUrl("/api/auth/login")

                // Nazwy parametrow logowania
                .usernameParameter("username")
                .passwordParameter("password")

                // Poprawne logowanie
                .successHandler((request, response, authentication) -> {

                    // Powiazanie WebSocket z sesja prowadzacego
                    request.getSession().setAttribute(
                            HostSocketBinding.ATTRIBUTE,
                            new HostSocketBinding(
                                    sessionRegistry,
                                    sender
                            )
                    );

                    response.setStatus(
                            HttpStatus.NO_CONTENT.value()
                    );
                })

                // Niepoprawne dane logowania
                .failureHandler((request, response, exception) -> {

                    response.setStatus(
                            HttpStatus.UNAUTHORIZED.value()
                    );
                })
        );

        // Wylaczenie HTTP Basic
        http.httpBasic(AbstractHttpConfigurer::disable);

        // Bezpieczne wylogowanie prowadzacego
        http.logout(logout -> logout

                // Adres wylogowania
                .logoutUrl("/api/auth/logout")

                // Uniewaznienie sesji HTTP
                .invalidateHttpSession(true)

                // Usuniecie uwierzytelnienia
                .clearAuthentication(true)

                // Usuniecie ciasteczka sesji
                .deleteCookies("JSESSIONID")

                // Poprawne wylogowanie
                .logoutSuccessHandler(
                        (request, response, authentication) -> {

                            response.setStatus(
                                    HttpStatus.NO_CONTENT.value()
                            );
                        }
                )
        );

        // Brak zapamietywania zadan
        http.requestCache(AbstractHttpConfigurer::disable);

        // Kody HTTP zamiast przekierowania do formularza
        http.exceptionHandling(exception -> exception

                .authenticationEntryPoint(
                        new HttpStatusEntryPoint(
                                HttpStatus.UNAUTHORIZED
                        )
                )

                .accessDeniedHandler(
                        (request, response, denied) ->
                                response.setStatus(
                                        HttpStatus.FORBIDDEN.value()
                                )
                )
        );

        return http.build();
    }
}
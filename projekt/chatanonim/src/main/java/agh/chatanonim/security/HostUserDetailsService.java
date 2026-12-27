package agh.chatanonim.security;

import agh.chatanonim.model.HostAccount;
import agh.chatanonim.repository.HostAccountRepository;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class HostUserDetailsService implements UserDetailsService {

    private final HostAccountRepository hostAccountRepository;

    // Konstruktor
    public HostUserDetailsService(
            HostAccountRepository hostAccountRepository) {

        this.hostAccountRepository = hostAccountRepository;
    }

    // Pobranie konta podczas logowania
    @Override
    public HostPrincipal loadUserByUsername(String username)
            throws UsernameNotFoundException {

        if (username == null || username.isBlank()) {

            throw new UsernameNotFoundException(
                    "Nieprawidlowe dane logowania"
            );
        }

        // Wyszukanie prowadzacego w bazie
        HostAccount account = hostAccountRepository
                .findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Nieprawidlowe dane logowania"
                ));

        // Utworzenie obiektu Spring Security
        return new HostPrincipal(account);
    }
}
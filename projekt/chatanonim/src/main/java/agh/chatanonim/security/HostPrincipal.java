package agh.chatanonim.security;

import agh.chatanonim.model.HostAccount;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public final class HostPrincipal
        implements UserDetails, CredentialsContainer {

    private static final long serialVersionUID = 1L;

    private final UUID hostId;
    private final String username;
    private transient String passwordHash;
    private final boolean enabled;

    // Konstruktor na podstawie konta prowadzacego
    public HostPrincipal(HostAccount account) {

        this.hostId = account.getId();
        this.username = account.getUsername();
        this.passwordHash = account.getPasswordHash();
        this.enabled = account.isEnabled();
    }

    // Identyfikator prowadzacego
    public UUID getHostId() {
        return hostId;
    }

    // Uprawnienia prowadzacego
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {

        return List.of(
                new SimpleGrantedAuthority("ROLE_HOST")
        );
    }

    // Hash hasla potrzebny podczas logowania
    @Override
    public String getPassword() {
        return passwordHash;
    }

    // Login prowadzacego
    @Override
    public String getUsername() {
        return username;
    }

    // Konto nie posiada daty waznosci
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    // Brak oddzielnego mechanizmu blokady konta
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    // Haslo nie posiada daty waznosci
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    // Sprawdzenie aktywnosci konta
    @Override
    public boolean isEnabled() {
        return enabled;
    }

    // Usuniecie hasha po uwierzytelnieniu
    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    // Bezpieczne wyswietlanie obiektu
    @Override
    public String toString() {

        return "HostPrincipal{" +
                "hostId=" + hostId +
                ", enabled=" + enabled +
                '}';
    }
}
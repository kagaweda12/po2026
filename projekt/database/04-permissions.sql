-- ChatAnonim - role i uprawnienia
-- Skrypt wykonywany jako administrator postgres
-- Haslo uzytkownika ustawiamy oddzielnie

CREATE ROLE chatanonim_app
    WITH LOGIN
    NOSUPERUSER
    NOCREATEDB
    NOCREATEROLE
    NOREPLICATION
    NOBYPASSRLS;

GRANT CONNECT ON DATABASE chatanonim
TO chatanonim_app;

GRANT USAGE ON SCHEMA core, registration, session
TO chatanonim_app;

-- Podstawowe uprawnienia do tabel aplikacji

GRANT SELECT, INSERT
      ON core.meeting,
          registration.registration,
          session.anonymous_participant,
          session.message,
          session.survey
          TO chatanonim_app;

-- Ochrona kont prowadzacych

REVOKE ALL
    ON core.host_account
    FROM PUBLIC;

REVOKE ALL
    ON core.host_account
    FROM chatanonim_app;

-- Aplikacja moze jedynie odczytywac konta

GRANT SELECT
    ON core.host_account
    TO chatanonim_app;


-- Etap 2 - ograniczenie uprawnien aplikacji
-- Skrypt wykonywany przez administratora PostgreSQL

BEGIN;

-- Odebranie uprawnien do aktualizacji i usuwania

REVOKE UPDATE, DELETE
    ON core.meeting,
    registration.registration,
    session.anonymous_participant,
    session.message,
    session.survey
    FROM chatanonim_app;

-- Zmiana statusu spotkania

GRANT UPDATE (status)
    ON core.meeting
    TO chatanonim_app;

-- Akceptacja i odrzucanie uczestnikow

GRANT UPDATE (status)
    ON registration.registration
    TO chatanonim_app;

-- Usuwanie danych rejestracyjnych

GRANT DELETE
    ON registration.registration
    TO chatanonim_app;

-- Blokowanie uczestnikow

-- Blokowanie uczestnikow i zapis przyczyny
GRANT UPDATE (blocked, block_reason)
    ON session.anonymous_participant
    TO chatanonim_app;

-- Uzupelnianie ankiet

GRANT UPDATE (score, comment, status)
    ON session.survey
    TO chatanonim_app;

COMMIT;
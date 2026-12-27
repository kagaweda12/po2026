-- ChatAnonim - etap 4.9
-- Utworzenie kont prowadzacych
-- Wykonac jako administrator PostgreSQL
-- Osobno w bazie glownej i testowej

BEGIN;

CREATE TABLE core.host_account (

                                   id UUID PRIMARY KEY,

                                   username VARCHAR(64) NOT NULL,

                                   password_hash TEXT NOT NULL,

                                   enabled BOOLEAN NOT NULL DEFAULT TRUE,

    -- Login nie moze sie powtarzac
                                   CONSTRAINT host_account_username_unique
                                       UNIQUE (username),

    -- Login od 3 do 64 znakow
                                   CONSTRAINT host_account_username_check
                                       CHECK (
                                           username ~ '^[a-z0-9._-]{3,64}$'
),

    -- Skrot hasla nie moze byc pusty
    CONSTRAINT host_account_password_hash_check
        CHECK (
            TRIM(password_hash) <> ''
        )
);

-- Odebranie uprawnien publicznych
REVOKE ALL
    ON core.host_account
    FROM PUBLIC;

-- Ograniczenie uprawnien aplikacji
REVOKE ALL
    ON core.host_account
    FROM chatanonim_app;

-- Aplikacja moze odczytywac konta prowadzacych
GRANT SELECT
    ON core.host_account
    TO chatanonim_app;

COMMIT;
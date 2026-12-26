-- ChatAnonim - etap 4.7
-- Rozroznienie przyczyn blokowania uczestnikow

BEGIN;

-- Dodanie przyczyny blokady
ALTER TABLE session.anonymous_participant
    ADD COLUMN block_reason VARCHAR(20);

-- Zachowanie informacji o dotychczasowych blokadach
UPDATE session.anonymous_participant
SET block_reason = 'UNKNOWN'
WHERE blocked = TRUE;

-- Kontrola poprawnosci przyczyny blokady
ALTER TABLE session.anonymous_participant
    ADD CONSTRAINT participant_block_reason_check
        CHECK (
            (blocked = FALSE AND block_reason IS NULL)
                OR
            (blocked = TRUE
                AND block_reason IS NOT NULL
                AND block_reason IN ('SPAM', 'MANUAL', 'UNKNOWN'))
            );

-- Rozszerzenie uprawnien aplikacji
GRANT UPDATE (block_reason)
    ON session.anonymous_participant
    TO chatanonim_app;

COMMIT;
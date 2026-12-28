-- ChatAnonim - etap 4.5
-- Obsluga samodzielnych wiadomosci prowadzacego

BEGIN;

-- Usuniecie poprzedniego ograniczenia
ALTER TABLE session.message
DROP CONSTRAINT message_check;

-- Dodanie nowego ograniczenia
ALTER TABLE session.message
    ADD CONSTRAINT message_author_reply_check
        CHECK (
            author_id IS NULL
                OR reply_to_id IS NULL
            );

COMMIT;
-- ChatAnonim - etap 4.7
-- Optymalizacja historii czatu i antyspamu

BEGIN;

-- Zabezpieczenie przed zmiana danych podczas migracji
LOCK TABLE session.message IN ACCESS EXCLUSIVE MODE;

-- Sprawdzenie zawartosci tabeli
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM session.message) THEN
        RAISE EXCEPTION
            'Tabela zawiera wiadomosci. Przerwano migracje.';
END IF;
END $$;

-- Automatyczna numeracja wiadomosci
ALTER TABLE session.message
    ADD COLUMN message_order BIGINT
        GENERATED ALWAYS AS IDENTITY;

-- Indeks do pobierania historii czatu
CREATE INDEX idx_message_history
    ON session.message (
                        meeting_id,
                        created_at,
                        message_order
        );

-- Indeks do obslugi antyspamu
CREATE INDEX idx_message_antispam
    ON session.message (
                        meeting_id,
                        author_id,
                        created_at
        );

COMMIT;
-- ChatAnonim - jednorazowe czyszczenie starych danych testowych.
-- Uruchom w bazie chatanonim jako postgres.
-- 1. Najpierw odczytaj pelny UUID:
-- SELECT id, name FROM core.meeting WHERE name = 'Wykład Java';
-- 2. Zastap UUID skladajacy sie z zer ponizej tym identyfikatorem.
-- 3. Uruchom caly skrypt. Sprawdz wynik SELECT na koncu.
-- 4. W TEJ SAMEJ zakladce wykonaj osobno COMMIT; aby zatwierdzic,
--    albo ROLLBACK; aby cofnac. Nie zamykaj zakladki przed decyzja.
-- Nie jest to skrypt produkcyjny do automatycznego usuwania spotkan.

BEGIN;

DO $$
DECLARE
test_id CONSTANT UUID := '00000000-0000-0000-0000-000000000000';
BEGIN
    IF current_database() <> 'chatanonim' THEN
        RAISE EXCEPTION 'Niepoprawna baza danych';
END IF;
    IF test_id = '00000000-0000-0000-0000-000000000000'::UUID THEN
        RAISE EXCEPTION 'Najpierw wpisz UUID testowego spotkania';
END IF;

    -- Dodatkowe zabezpieczenie: rozpoznaj wczesniejszy rekord testowy.
    PERFORM 1 FROM core.meeting
    WHERE id = test_id AND name = 'Wykład Java'
    FOR UPDATE;
IF NOT FOUND THEN
        RAISE EXCEPTION 'Nie znaleziono wskazanego spotkania testowego';
END IF;

    IF NOT EXISTS (
        SELECT 1 FROM session.anonymous_participant
        WHERE meeting_id = test_id AND anonymous_id = 4821
          AND token_hash = repeat('a', 64)
    ) THEN
        RAISE EXCEPTION 'Brak oczekiwanej testowej sesji - przerwano czyszczenie';
END IF;

DELETE FROM session.survey WHERE meeting_id = test_id;
DELETE FROM session.message WHERE meeting_id = test_id;
DELETE FROM session.anonymous_participant WHERE meeting_id = test_id;
DELETE FROM registration.registration WHERE meeting_id = test_id;
DELETE FROM core.meeting WHERE id = test_id;
END;
$$;

-- Liczniki wszystkich tabel; w obecnej lokalnej bazie oczekujemy samych zer.
SELECT 'core.meeting' AS tabela, count(*) AS liczba_rekordow FROM core.meeting
UNION ALL
SELECT 'registration.registration', count(*) FROM registration.registration
UNION ALL
SELECT 'session.anonymous_participant', count(*) FROM session.anonymous_participant
UNION ALL
SELECT 'session.message', count(*) FROM session.message
UNION ALL
SELECT 'session.survey', count(*) FROM session.survey;

-- Celowo bez COMMIT. Zatwierdz recznie po sprawdzeniu wynikow.

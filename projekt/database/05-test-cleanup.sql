-- Funkcja sprzątająca dane testów rollbacku

BEGIN;

DO $$
BEGIN
    IF current_database() <> 'chatanonim_test' THEN
        RAISE EXCEPTION 'Nieprawidlowa baza danych';
END IF;
END $$;

CREATE SCHEMA IF NOT EXISTS test_support;

CREATE OR REPLACE FUNCTION test_support.cleanup_rollback_test(
    p_meeting_id UUID
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, pg_temp
AS $$
BEGIN

    IF current_database() <> 'chatanonim_test' THEN
        RAISE EXCEPTION 'Nieprawidlowa baza danych';
END IF;

    -- Sprawdzenie, czy spotkanie pochodzi z testu
    PERFORM 1
    FROM core.meeting
    WHERE id = p_meeting_id
      AND starts_with(name, 'TEST_ROLLBACK_')
    FOR UPDATE;

IF NOT FOUND THEN
        RAISE EXCEPTION 'Brak wskazanego spotkania testowego';
END IF;

DELETE FROM session.survey
WHERE meeting_id = p_meeting_id;

DELETE FROM session.message
WHERE meeting_id = p_meeting_id;

DELETE FROM session.anonymous_participant
WHERE meeting_id = p_meeting_id;

DELETE FROM registration.registration
WHERE meeting_id = p_meeting_id;

DELETE FROM core.meeting
WHERE id = p_meeting_id;

END;
$$;

REVOKE ALL ON FUNCTION
    test_support.cleanup_rollback_test(UUID)
    FROM PUBLIC;

GRANT USAGE ON SCHEMA test_support
TO chatanonim_app;

GRANT EXECUTE ON FUNCTION
test_support.cleanup_rollback_test(UUID)
TO chatanonim_app;

COMMIT;
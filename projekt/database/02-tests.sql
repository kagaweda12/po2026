-- ChatAnonim - testy integracyjne struktury PostgreSQL
-- Uruchom caly plik w bazie chatanonim jako postgres (pgAdmin, F5).
-- Dane testowe sa niezalezne od istniejacych spotkan.
-- Po bledzie wykonaj ROLLBACK w tej samej zakladce.

BEGIN;
SET LOCAL ROLE chatanonim_app;

DO $$
DECLARE
a UUID := gen_random_uuid();
    b UUID := gen_random_uuid();
    host UUID := gen_random_uuid();
    q UUID := gen_random_uuid();
    status_test TEXT;
    score_test INTEGER;
BEGIN
    -- 1. Spotkania: domyslny status i niedozwolony status.
INSERT INTO core.meeting (id, name, host_id)
VALUES (a, 'TEST SQL A', host), (b, 'TEST SQL B', host);

SELECT status INTO status_test FROM core.meeting WHERE id = a;
IF status_test IS DISTINCT FROM 'REGISTRATION' THEN
        RAISE EXCEPTION 'Niepoprawny domyslny status spotkania';
END IF;

BEGIN
UPDATE core.meeting SET status = 'STARTED' WHERE id = a;
RAISE EXCEPTION 'Zaakceptowano niepoprawny status';
EXCEPTION WHEN check_violation THEN
        NULL;
END;
    RAISE NOTICE 'OK 1 - spotkania';

    -- 2. Rejestracja: domyslny status, duplikat, domena i klucz obcy.
INSERT INTO registration.registration (id, meeting_id, email)
VALUES (gen_random_uuid(), a, 'test@student.agh.edu.pl'),
       (gen_random_uuid(), b, 'test@student.agh.edu.pl');

SELECT status INTO status_test FROM registration.registration
WHERE meeting_id = a;
IF status_test IS DISTINCT FROM 'PENDING' THEN
        RAISE EXCEPTION 'Niepoprawny domyslny status zgloszenia';
END IF;

BEGIN
INSERT INTO registration.registration (id, meeting_id, email)
VALUES (gen_random_uuid(), a, 'test@student.agh.edu.pl');
RAISE EXCEPTION 'Zaakceptowano duplikat zgloszenia';
EXCEPTION WHEN unique_violation THEN
        NULL;
END;

BEGIN
INSERT INTO registration.registration (id, meeting_id, email)
VALUES (gen_random_uuid(), a, 'test@example.com');
RAISE EXCEPTION 'Zaakceptowano niedozwolona domene';
EXCEPTION WHEN check_violation THEN
        NULL;
END;

BEGIN
INSERT INTO registration.registration (id, meeting_id, email)
VALUES (gen_random_uuid(), gen_random_uuid(), 'test@agh.edu.pl');
RAISE EXCEPTION 'Zaakceptowano nieistniejace spotkanie';
EXCEPTION WHEN foreign_key_violation THEN
        NULL;
END;
UPDATE registration.registration SET status = 'ACCEPTED'
WHERE meeting_id IN (a, b);
RAISE NOTICE 'OK 2 - rejestracja';

    -- 3. Sesje: zlozony PK, format hasha, blokada.
INSERT INTO session.anonymous_participant
(meeting_id, anonymous_id, token_hash)
VALUES (a, 4821, repeat('a', 64)), (b, 4821, repeat('a', 64));

IF (SELECT blocked FROM session.anonymous_participant
    WHERE meeting_id = a AND anonymous_id = 4821) IS DISTINCT FROM FALSE THEN
        RAISE EXCEPTION 'Niepoprawna domyslna blokada';
END IF;

BEGIN
INSERT INTO session.anonymous_participant
(meeting_id, anonymous_id, token_hash)
VALUES (a, 4821, repeat('b', 64));
RAISE EXCEPTION 'Zaakceptowano duplikat anonymous_id';
EXCEPTION WHEN unique_violation THEN
        NULL;
END;

BEGIN
INSERT INTO session.anonymous_participant
(meeting_id, anonymous_id, token_hash)
VALUES (a, 9998, 'bledny_hash');
RAISE EXCEPTION 'Zaakceptowano niepoprawny hash';
EXCEPTION WHEN check_violation THEN
        NULL;
END;

UPDATE session.anonymous_participant
SET blocked = TRUE, block_reason = 'MANUAL'
WHERE meeting_id = a AND anonymous_id = 4821;
IF (SELECT blocked FROM session.anonymous_participant
    WHERE meeting_id = a AND anonymous_id = 4821) IS DISTINCT FROM TRUE THEN
        RAISE EXCEPTION 'Nie udalo sie zablokowac uczestnika';
END IF;
UPDATE session.anonymous_participant
SET blocked = FALSE, block_reason = NULL
WHERE meeting_id = a AND anonymous_id = 4821;
RAISE NOTICE 'OK 3 - anonimowe sesje';

    -- 4. Wiadomosci: pytania, odpowiedzi i klucze obce.
UPDATE core.meeting SET status = 'CHAT' WHERE id IN (a, b);
INSERT INTO session.message (id, meeting_id, author_id, text)
VALUES (q, a, 4821, 'Pytanie A'),
       (gen_random_uuid(), b, 4821, 'Pytanie B');

INSERT INTO session.message (id, meeting_id, reply_to_id, text)
VALUES (gen_random_uuid(), a, q, 'Odpowiedz A');
INSERT INTO session.message (id, meeting_id, reply_to_id, text)
SELECT gen_random_uuid(), b, id, 'Odpowiedz B'
FROM session.message WHERE meeting_id = b AND author_id = 4821;

BEGIN
INSERT INTO session.message (id, meeting_id, author_id, text)
VALUES (gen_random_uuid(), a, 9999, 'Nieistniejacy autor');
RAISE EXCEPTION 'Zaakceptowano nieistniejacego autora';
EXCEPTION WHEN foreign_key_violation THEN
        NULL;
END;

BEGIN
INSERT INTO session.message (id, meeting_id, reply_to_id, text)
VALUES (gen_random_uuid(), b, q, 'Odpowiedz do innego spotkania');
RAISE EXCEPTION 'Zaakceptowano odpowiedz do innego spotkania';
EXCEPTION WHEN foreign_key_violation THEN
        NULL;
END;

-- Samodzielna wiadomosc prowadzacego
INSERT INTO session.message (
    id, meeting_id, author_id, reply_to_id, text
)
VALUES (
           gen_random_uuid(), a, NULL, NULL,
           'Witam wszystkich na spotkaniu'
       );

-- Uczestnik nie moze odpowiadac na pytania
BEGIN
INSERT INTO session.message (
    id, meeting_id, author_id, reply_to_id, text
)
VALUES (
           gen_random_uuid(), a, 4821, q,
           'Niedozwolona odpowiedz uczestnika'
       );

RAISE EXCEPTION
        'Zaakceptowano odpowiedz uczestnika';

EXCEPTION WHEN check_violation THEN
    NULL;
END;
    RAISE NOTICE 'OK 4 - wiadomosci';

    -- 5. Ankiety: jedna na osobe, zakres ocen i zgodnosc statusu.
UPDATE core.meeting SET status = 'SURVEY' WHERE id IN (a, b);
INSERT INTO session.survey (meeting_id, anonymous_id)
VALUES (a, 4821), (b, 4821);

BEGIN
INSERT INTO session.survey (meeting_id, anonymous_id)
VALUES (a, 4821);
RAISE EXCEPTION 'Zaakceptowano druga ankiete';
EXCEPTION WHEN unique_violation THEN
        NULL;
END;

BEGIN
UPDATE session.survey SET status = 'SUBMITTED', score = 101
WHERE meeting_id = a AND anonymous_id = 4821;
RAISE EXCEPTION 'Zaakceptowano ocene 101';
EXCEPTION WHEN check_violation THEN
        NULL;
END;

BEGIN
UPDATE session.survey SET status = 'SUBMITTED'
WHERE meeting_id = a AND anonymous_id = 4821;
RAISE EXCEPTION 'Zaakceptowano ankiete bez oceny';
EXCEPTION WHEN check_violation THEN
        NULL;
END;

UPDATE session.survey SET status = 'SUBMITTED', score = 0
WHERE meeting_id = a AND anonymous_id = 4821;
SELECT score INTO score_test FROM session.survey
WHERE meeting_id = a AND anonymous_id = 4821;
IF score_test IS DISTINCT FROM 0 THEN
        RAISE EXCEPTION 'Nie zapisano poprawnej oceny 0';
END IF;
UPDATE session.survey SET status = 'SKIPPED'
WHERE meeting_id = b AND anonymous_id = 4821;
RAISE NOTICE 'OK 5 - ankiety';

-- 6. Usuwanie zgloszen i izolacja spotkan

UPDATE core.meeting
SET status = 'FINISHED'
WHERE id IN (a, b);

-- Usuniecie zgloszen spotkania A
DELETE FROM registration.registration
WHERE meeting_id = a;

-- Sprawdzenie usuniecia zgloszen
IF EXISTS (
    SELECT 1
    FROM registration.registration
    WHERE meeting_id = a
) THEN
    RAISE EXCEPTION
        'Nie usunieto zgloszen spotkania A';
END IF;

-- Sprawdzenie zachowania danych spotkania B
IF (SELECT count(*) FROM core.meeting
    WHERE id = b) <> 1

    OR (SELECT count(*) FROM registration.registration
        WHERE meeting_id = b) <> 1

    OR (SELECT count(*) FROM session.anonymous_participant
        WHERE meeting_id = b) <> 1

    OR (SELECT count(*) FROM session.message
        WHERE meeting_id = b) <> 2

    OR (SELECT count(*) FROM session.survey
        WHERE meeting_id = b) <> 1 THEN

    RAISE EXCEPTION
        'Naruszono dane spotkania B';

END IF;

RAISE NOTICE 'OK 6 - usuwanie zgloszen i izolacja spotkan';

    -- 7. Sprawdzenie ograniczen roli aplikacji

IF has_schema_privilege(
        current_user, 'core', 'CREATE'
    )

    OR has_table_privilege(
        current_user, 'core.meeting', 'TRUNCATE'
    )

    OR has_table_privilege(
        current_user, 'core.meeting', 'DELETE'
    )

    OR has_table_privilege(
        current_user, 'session.message', 'DELETE'
    )

    OR has_table_privilege(
        current_user, 'session.anonymous_participant', 'DELETE'
    )

    OR has_table_privilege(
        current_user, 'session.survey', 'DELETE'
    )

    OR NOT has_table_privilege(
        current_user, 'registration.registration', 'DELETE'
    ) THEN

    RAISE EXCEPTION
        'Niepoprawne uprawnienia roli aplikacji';

END IF;

RAISE NOTICE 'OK 7 - uprawnienia';

-- 8. Konta prowadzacych i uprawnienia

IF NOT has_table_privilege(
        current_user,
        'core.host_account',
        'SELECT'
    )

    OR has_any_column_privilege(
        current_user,
        'core.host_account',
        'INSERT'
    )

    OR has_any_column_privilege(
        current_user,
        'core.host_account',
        'UPDATE'
    )

    OR has_table_privilege(
        current_user,
        'core.host_account',
        'DELETE'
    )

    OR has_table_privilege(
        current_user,
        'core.host_account',
        'TRUNCATE'
    ) THEN

    RAISE EXCEPTION
        'Niepoprawne uprawnienia do kont prowadzacych';

END IF;

-- Sprawdzenie mozliwosci odczytu kont

PERFORM id, username, password_hash, enabled
FROM core.host_account
LIMIT 1;

END;
$$;

-- Powrot do roli administratora
RESET ROLE;

DO $$
DECLARE
host_test UUID := gen_random_uuid();

    login_test TEXT :=
        'test_' || replace(gen_random_uuid()::text, '-', '');

    enabled_test BOOLEAN;

BEGIN

    -- Utworzenie testowego konta

INSERT INTO core.host_account (
    id,
    username,
    password_hash
)
VALUES (
           host_test,
           login_test,
           'TEST_HASH_ONLY'
       );

-- Sprawdzenie domyslnej aktywnosci konta

SELECT enabled
INTO enabled_test
FROM core.host_account
WHERE id = host_test;

IF enabled_test IS DISTINCT FROM TRUE THEN

        RAISE EXCEPTION
            'Niepoprawna domyslna aktywnosc konta';

END IF;

    -- Powtorzony login

BEGIN

INSERT INTO core.host_account (
    id, username, password_hash
)
VALUES (
           gen_random_uuid(),
           login_test,
           'TEST_HASH_ONLY'
       );

RAISE EXCEPTION
            'Zaakceptowano powtorzony login';

EXCEPTION
        WHEN unique_violation THEN
            NULL;
END;

    -- Zbyt krotki login

BEGIN

INSERT INTO core.host_account (
    id, username, password_hash
)
VALUES (
           gen_random_uuid(),
           'ab',
           'TEST_HASH_ONLY'
       );

RAISE EXCEPTION
            'Zaakceptowano zbyt krotki login';

EXCEPTION
        WHEN check_violation THEN
            NULL;
END;

    -- Niedozwolone znaki w loginie

BEGIN

INSERT INTO core.host_account (
    id, username, password_hash
)
VALUES (
           gen_random_uuid(),
           'test@host',
           'TEST_HASH_ONLY'
       );

RAISE EXCEPTION
            'Zaakceptowano niedozwolone znaki';

EXCEPTION
        WHEN check_violation THEN
            NULL;
END;

    -- Pusty skrot hasla

BEGIN

INSERT INTO core.host_account (
    id, username, password_hash
)
VALUES (
           gen_random_uuid(),
           login_test || '_2',
           '   '
       );

RAISE EXCEPTION
            'Zaakceptowano pusty skrot hasla';

EXCEPTION
        WHEN check_violation THEN
            NULL;
END;

    -- Dezaktywacja konta

UPDATE core.host_account
SET enabled = FALSE
WHERE id = host_test;

SELECT enabled
INTO enabled_test
FROM core.host_account
WHERE id = host_test;

IF enabled_test IS DISTINCT FROM FALSE THEN

        RAISE EXCEPTION
            'Nie udalo sie dezaktywowac konta';

END IF;

    RAISE NOTICE 'OK 8 - konta prowadzacych';

    RAISE NOTICE
        'Wszystkie 8 grup testow SQL zaliczone';

END;
$$;

-- Wycofanie wszystkich danych testowych
ROLLBACK;

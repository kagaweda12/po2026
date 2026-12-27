-- ChatAnonim - struktura bazy danych PostgreSQL
-- Skrypt wykonywany w bazie chatanonim

-- Tworzenie schematów
CREATE SCHEMA IF NOT EXISTS core;
CREATE SCHEMA IF NOT EXISTS registration;
CREATE SCHEMA IF NOT EXISTS session;

-- Konta prowadzacych

CREATE TABLE core.host_account (

                                   id UUID PRIMARY KEY,

                                   username VARCHAR(64) NOT NULL,

                                   password_hash TEXT NOT NULL,

                                   enabled BOOLEAN NOT NULL DEFAULT TRUE,

                                   CONSTRAINT host_account_username_unique
                                       UNIQUE (username),

                                   CONSTRAINT host_account_username_check
                                       CHECK (
                                           username ~ '^[a-z0-9._-]{3,64}$'
),

    CONSTRAINT host_account_password_hash_check
        CHECK (
            TRIM(password_hash) <> ''
        )
);
CREATE TABLE core.meeting (
    id UUID PRIMARY KEY,
    name TEXT NOT NULL,
    host_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'REGISTRATION',

    CHECK (TRIM(name) <> ''),
        CHECK (status IN (
            'REGISTRATION',
            'CHAT',
            'SURVEY',
            'FINISHED'
                         ))
);
CREATE TABLE registration.registration (
                                           id UUID PRIMARY KEY,
                                           meeting_id UUID NOT NULL,
                                           email TEXT NOT NULL,
                                           status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

                                           FOREIGN KEY (meeting_id)
                                               REFERENCES core.meeting(id),

                                           UNIQUE (meeting_id, email),

                                           CHECK (email = LOWER(email)),

                                           CHECK (email ~ '^[^@[:space:]]+@(student[.]agh[.]edu[.]pl|agh[.]edu[.]pl)$'),

    CHECK (status IN (
        'PENDING',
        'ACCEPTED',
        'REJECTED'
    ))
);
CREATE TABLE session.anonymous_participant (
                                               meeting_id UUID NOT NULL,
                                               anonymous_id INTEGER NOT NULL,
                                               token_hash TEXT NOT NULL,
                                               blocked BOOLEAN NOT NULL DEFAULT FALSE,
                                               block_reason VARCHAR(20),

                                               CONSTRAINT participant_block_reason_check
                                                   CHECK (
                                                       (blocked = FALSE AND block_reason IS NULL)
                                                           OR
                                                       (blocked = TRUE
                                                           AND block_reason IS NOT NULL
                                                           AND block_reason IN ('SPAM', 'MANUAL', 'UNKNOWN'))
                                                       ),

                                               PRIMARY KEY (meeting_id, anonymous_id),

                                               FOREIGN KEY (meeting_id)
                                                   REFERENCES core.meeting(id),

                                               UNIQUE (meeting_id, token_hash),

                                               CHECK (anonymous_id > 0),

                                               CHECK (token_hash ~ '^[0-9a-f]{64}$')
    );
CREATE TABLE session.message (
                                 id UUID PRIMARY KEY,
                                 meeting_id UUID NOT NULL,
                                 author_id INTEGER,
                                 reply_to_id UUID,
                                 text TEXT NOT NULL,
                                 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                 message_order BIGINT GENERATED ALWAYS AS IDENTITY,

                                 UNIQUE (meeting_id, id),

                                 FOREIGN KEY (meeting_id)
                                     REFERENCES core.meeting(id),

                                 FOREIGN KEY (meeting_id, author_id)
                                     REFERENCES session.anonymous_participant
                                         (meeting_id, anonymous_id),

                                 FOREIGN KEY (meeting_id, reply_to_id)
                                     REFERENCES session.message(meeting_id, id),

                                 CHECK (TRIM(text) <> ''),

                                 CONSTRAINT message_author_reply_check
                                     CHECK (
                                         author_id IS NULL
                                             OR reply_to_id IS NULL
                                         ),

                                 CHECK (reply_to_id <> id)
);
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

CREATE TABLE session.survey (
                                meeting_id UUID NOT NULL,
                                anonymous_id INTEGER NOT NULL,
                                score INTEGER,
                                comment TEXT,
                                status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

                                PRIMARY KEY (meeting_id, anonymous_id),

                                FOREIGN KEY (meeting_id, anonymous_id)
                                    REFERENCES session.anonymous_participant
                                        (meeting_id, anonymous_id),

                                CHECK (score BETWEEN 0 AND 100),

                                CHECK (
                                    (status = 'PENDING'
                                        AND score IS NULL
                                        AND comment IS NULL)
                                        OR
                                    (status = 'SUBMITTED'
                                        AND score IS NOT NULL)
                                        OR
                                    (status = 'SKIPPED'
                                        AND score IS NULL
                                        AND comment IS NULL)
                                    )
);
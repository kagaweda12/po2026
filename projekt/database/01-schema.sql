-- ChatAnonim - struktura bazy danych PostgreSQL
-- Skrypt wykonywany w bazie chatanonim

-- Tworzenie schematów
CREATE SCHEMA IF NOT EXISTS core;
CREATE SCHEMA IF NOT EXISTS registration;
CREATE SCHEMA IF NOT EXISTS session;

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

                                 UNIQUE (meeting_id, id),

                                 FOREIGN KEY (meeting_id)
                                     REFERENCES core.meeting(id),

                                 FOREIGN KEY (meeting_id, author_id)
                                     REFERENCES session.anonymous_participant
                                         (meeting_id, anonymous_id),

                                 FOREIGN KEY (meeting_id, reply_to_id)
                                     REFERENCES session.message(meeting_id, id),

                                 CHECK (TRIM(text) <> ''),

                                 CHECK (
                                     (author_id IS NOT NULL AND reply_to_id IS NULL)
                                         OR
                                     (author_id IS NULL AND reply_to_id IS NOT NULL)
                                     ),

                                 CHECK (reply_to_id <> id)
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
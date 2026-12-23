-- Ochrona danych uczestników w logach PostgreSQL

-- Baza główna

ALTER ROLE chatanonim_app
IN DATABASE chatanonim
SET log_parameter_max_length = 0;

ALTER ROLE chatanonim_app
IN DATABASE chatanonim
SET log_parameter_max_length_on_error = 0;

ALTER ROLE chatanonim_app
IN DATABASE chatanonim
SET log_error_verbosity = 'terse';

-- Baza testowa

ALTER ROLE chatanonim_app
IN DATABASE chatanonim_test
SET log_parameter_max_length = 0;

ALTER ROLE chatanonim_app
IN DATABASE chatanonim_test
SET log_parameter_max_length_on_error = 0;

ALTER ROLE chatanonim_app
IN DATABASE chatanonim_test
SET log_error_verbosity = 'terse';
#!/usr/bin/env bash
(
set -euo pipefail

: "${DOCFLOW_DB_MIGRATION_PASSWORD:?Defina a senha de migracao}"
: "${DOCFLOW_DB_RUNTIME_PASSWORD:?Defina a senha de runtime}"

psql --no-psqlrc --set ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<'SQL'
\getenv migration_password DOCFLOW_DB_MIGRATION_PASSWORD
\getenv runtime_password DOCFLOW_DB_RUNTIME_PASSWORD

BEGIN;
CREATE ROLE docflow_migrator LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS
    PASSWORD :'migration_password';
CREATE ROLE docflow_runtime LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS
    PASSWORD :'runtime_password';

REVOKE ALL ON DATABASE app_db FROM PUBLIC;
ALTER DATABASE app_db OWNER TO docflow_migrator;
GRANT CONNECT ON DATABASE app_db TO docflow_runtime;
REVOKE ALL ON SCHEMA public FROM PUBLIC;

CREATE SCHEMA docflow_meta AUTHORIZATION docflow_migrator;
CREATE SCHEMA extensions;
CREATE EXTENSION vector WITH SCHEMA extensions;
GRANT USAGE ON SCHEMA extensions TO docflow_migrator, docflow_runtime;

ALTER ROLE docflow_migrator IN DATABASE app_db SET timezone TO 'UTC';
ALTER ROLE docflow_runtime IN DATABASE app_db SET timezone TO 'UTC';
ALTER ROLE docflow_migrator IN DATABASE app_db SET search_path TO pg_catalog, app, extensions;
ALTER ROLE docflow_runtime IN DATABASE app_db SET search_path TO pg_catalog, app, extensions;
COMMIT;
SQL
)

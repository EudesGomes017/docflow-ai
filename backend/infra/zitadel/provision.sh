#!/usr/bin/env bash
set -euo pipefail
umask 077
if [[ ! "$DOCFLOW_ZITADEL_DB_PASSWORD" =~ ^[A-Za-z0-9._~-]{24,}$ ]]; then
    printf '%s\n' 'Use uma senha de banco com pelo menos 24 caracteres não reservados em URLs.' >&2
    exit 1
fi

mkdir -p /bootstrap/private
if [[ "$(stat -c '%u:%g:%a' /bootstrap/private)" != 10001:10001:700 ]]; then
    chmod 0700 /bootstrap/private
    chown 10001:10001 /bootstrap/private
fi

psql -X -q -h postgres -U docflow_admin -d postgres -v ON_ERROR_STOP=1 <<'SQL'
\getenv password DOCFLOW_ZITADEL_DB_PASSWORD
SELECT pg_advisory_lock(16842, 1);
SELECT format('CREATE ROLE docflow_zitadel LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS PASSWORD %L', :'password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'docflow_zitadel')
\gexec
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'docflow_zitadel'
        AND rolcanlogin AND NOT (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls))
        OR EXISTS (SELECT FROM pg_auth_members WHERE member = 'docflow_zitadel'::regrole)
        OR EXISTS (SELECT FROM pg_database WHERE datname = 'zitadel_db' AND datdba <> 'docflow_zitadel'::regrole)
    THEN RAISE EXCEPTION 'Invalid ownership or privileges for ZITADEL';
    END IF;
END $$;
SELECT 'CREATE DATABASE zitadel_db OWNER docflow_zitadel'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'zitadel_db')
\gexec
REVOKE ALL ON DATABASE zitadel_db FROM PUBLIC;
SQL

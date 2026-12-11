#!/usr/bin/env bash
# Legt die beiden Datenbankrollen und die Datenbank an.
# Läuft im offiziellen postgres-Image automatisch beim ersten Start (docker-entrypoint-initdb.d).
# Lokal: PGUSER=postgres FSB_DB_OWNER_PASSWORD=... FSB_DB_APP_PASSWORD=... ./init-roles.sh
set -euo pipefail

: "${FSB_DB_NAME:=fuersorgebuch}"
: "${FSB_DB_OWNER_USER:=fsb_owner}"
: "${FSB_DB_APP_USER:=fsb_app}"
: "${FSB_DB_OWNER_PASSWORD:?FSB_DB_OWNER_PASSWORD fehlt}"
: "${FSB_DB_APP_PASSWORD:?FSB_DB_APP_PASSWORD fehlt}"

psql -v ON_ERROR_STOP=1 --username "${POSTGRES_USER:-${PGUSER:-postgres}}" --dbname postgres \
  -v owner="$FSB_DB_OWNER_USER" -v app="$FSB_DB_APP_USER" \
  -v owner_pw="$FSB_DB_OWNER_PASSWORD" -v app_pw="$FSB_DB_APP_PASSWORD" -v db="$FSB_DB_NAME" <<'SQL'
create role :"owner" login password :'owner_pw';
-- Anwendungsrolle: kein Eigentümer, unterliegt Row-Level Security
create role :"app" login password :'app_pw' nosuperuser nocreatedb nocreaterole nobypassrls;
create database :"db" owner :"owner";
\connect :"db"
revoke all on schema public from public;
grant usage on schema public to :"app";
SQL

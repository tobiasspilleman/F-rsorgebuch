-- Modul identity: Nutzer, TOTP, Passkeys (Tabellen nach Spring-Security-Schema)

create table app_user (
    id              uuid primary key,
    email           text        not null,
    display_name    text        not null,
    password_hash   text,
    totp_secret_enc text,
    totp_enabled    boolean     not null default false,
    totp_last_step  bigint,
    created_at      timestamptz not null default now(),
    deleted_at      timestamptz,
    deleted_by      uuid
);
create unique index app_user_email_uq on app_user (lower(email));

-- Passkeys: Schema von JdbcPublicKeyCredentialUserEntityRepository und JdbcUserCredentialRepository.
-- name = id des app_user (UUID als Text), damit Authentication.getName() überall die Nutzer-ID ist.
create table user_entities (
    id           varchar(1000) not null,
    name         varchar(100)  not null,
    display_name varchar(200),
    primary key (id)
);

create table user_credentials (
    credential_id                varchar(1000) not null,
    user_entity_user_id          varchar(1000) not null,
    public_key                   bytea         not null,
    signature_count              bigint,
    uv_initialized               boolean,
    backup_eligible              boolean       not null,
    authenticator_transports     varchar(1000),
    public_key_credential_type   varchar(100),
    backup_state                 boolean       not null,
    attestation_object           bytea,
    attestation_client_data_json bytea,
    created                      timestamp,
    last_used                    timestamp,
    label                        varchar(1000) not null,
    primary key (credential_id)
);
create index user_credentials_user_idx on user_credentials (user_entity_user_id);

grant select, insert, update on app_user to ${appRole};
grant select, insert, update, delete on user_entities, user_credentials to ${appRole};

-- Modul audit: Änderungsprotokoll mit Hash-Kette.
-- hash = SHA-256(prev_hash + kanonisches JSON des Ereignisses). Eine Kette je Buch, eine für buchlose Ereignisse.
-- Die Anwendungsrolle darf nur SELECT und INSERT. Ein Trigger blockiert UPDATE und DELETE zusätzlich.

create table audit_event (
    seq          bigint primary key,
    book_id      uuid references book (id),
    actor_id     uuid references app_user (id),
    action       text        not null,
    entity       text        not null,
    entity_id    text,
    payload_json text        not null,
    prev_hash    char(64)    not null,
    hash         char(64)    not null unique,
    created_at   timestamptz not null
);
create sequence audit_event_seq;
create index audit_event_book_idx on audit_event (book_id, seq);

create function audit_event_immutable() returns trigger
    language plpgsql
as $$ begin raise exception 'audit_event ist unveränderlich'; end $$;

create trigger audit_event_no_update before update or delete or truncate on audit_event
    for each statement execute function audit_event_immutable();

alter table audit_event enable row level security;
create policy audit_select on audit_event for select using (
    (book_id is null and actor_id = app_current_user()) or app_is_member(book_id)
);
create policy audit_insert on audit_event for insert with check (
    actor_id is not distinct from app_current_user()
    and (book_id is null or app_is_member(book_id))
);

-- Letzter Hash einer Kette, unabhängig von der Sichtbarkeit für den aktuellen Nutzer
create function audit_last_hash(b uuid) returns char(64)
    language sql stable security definer set search_path = public
as $$
    select hash from audit_event
    where book_id is not distinct from b
    order by seq desc limit 1
$$;

-- Für den Prüfjob: alle Ereignisse seitenweise, unabhängig von RLS
create function audit_events_for_verification(after_seq bigint, max_rows int)
    returns setof audit_event
    language sql stable security definer set search_path = public
as $$ select * from audit_event where seq > after_seq order by seq limit max_rows $$;

grant select, insert on audit_event to ${appRole};
grant usage on sequence audit_event_seq to ${appRole};
grant execute on function audit_last_hash(uuid), audit_events_for_verification(bigint, int) to ${appRole};

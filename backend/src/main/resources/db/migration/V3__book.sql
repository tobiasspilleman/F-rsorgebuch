-- Modul book: Buch und Mitgliedschaften. Zugriff über Row-Level Security an die Mitgliedschaft gebunden.

create table book (
    id                  uuid primary key,
    ward_name           text        not null,
    court_file_no       text,
    representation_type text        not null check (representation_type in ('BEFREIT', 'NICHT_BEFREIT', 'VOLLMACHT')),
    created_at          timestamptz not null default now(),
    created_by          uuid        not null references app_user (id),
    deleted_at          timestamptz,
    deleted_by          uuid references app_user (id)
);

create table membership (
    book_id        uuid        not null references book (id),
    user_id        uuid        not null references app_user (id),
    role           text        not null check (role in ('VERWALTER', 'MITWIRKEND', 'LESEND', 'BETREUTER')),
    can_see_health boolean     not null default false,
    created_at     timestamptz not null default now(),
    primary key (book_id, user_id)
);
-- Genau ein Verwalter je Buch
create unique index membership_one_verwalter on membership (book_id) where role = 'VERWALTER';
create index membership_user_idx on membership (user_id);

-- security definer: Funktionen laufen mit den Rechten des Eigentümers und umgehen RLS,
-- damit Policies auf membership nicht rekursiv auf sich selbst zugreifen.
create function app_book_role(b uuid) returns text
    language sql stable security definer set search_path = public
as $$ select m.role from membership m where m.book_id = b and m.user_id = app_current_user() $$;

create function app_is_member(b uuid) returns boolean
    language sql stable security definer set search_path = public
as $$ select app_book_role(b) is not null $$;

create function app_book_creator(b uuid) returns uuid
    language sql stable security definer set search_path = public
as $$ select created_by from book where id = b $$;

create function app_book_has_members(b uuid) returns boolean
    language sql stable security definer set search_path = public
as $$ select exists (select 1 from membership where book_id = b) $$;

alter table book enable row level security;
create policy book_select on book for select using (app_is_member(id));
create policy book_insert on book for insert with check (created_by = app_current_user());
create policy book_update on book for update using (app_book_role(id) = 'VERWALTER');

alter table membership enable row level security;
create policy membership_select on membership for select using (app_is_member(book_id));
-- Einfügen: der Verwalter des Buchs, oder der Ersteller trägt sich als erster Verwalter ein
create policy membership_insert on membership for insert with check (
    app_book_role(book_id) = 'VERWALTER'
    or (role = 'VERWALTER'
        and user_id = app_current_user()
        and app_book_creator(book_id) = app_current_user()
        and not app_book_has_members(book_id))
);
create policy membership_update on membership for update using (app_book_role(book_id) = 'VERWALTER');
create policy membership_delete on membership for delete using (app_book_role(book_id) = 'VERWALTER');

grant select, insert, update on book to ${appRole};
grant select, insert, update, delete on membership to ${appRole};
grant execute on function app_book_role(uuid), app_is_member(uuid), app_book_creator(uuid), app_book_has_members(uuid) to ${appRole};

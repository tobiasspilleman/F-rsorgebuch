-- Grundfunktionen für Row-Level Security.
-- Die Anwendung setzt pro Transaktion: select set_config('app.user_id', '<uuid>', true)

create function app_current_user() returns uuid
    language sql stable
as $$ select nullif(current_setting('app.user_id', true), '')::uuid $$;

grant execute on function app_current_user() to ${appRole};

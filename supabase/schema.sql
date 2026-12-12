-- MoniMed - Supabase PostgreSQL Schema, RLS, RPC, FCM Trigger & PowerSync Publication
-- Aligned with the 3 user flows: Dependent Patient, Autonomous Patient, and Multi-Patient Caregiver.

-- 0. EXTENSIONS
create extension if not exists pg_net with schema extensions;

-- 1. TABLES
-- UUID primary keys enable offline-first inserts via PowerSync.
-- `schedules` is stored as JSON/TEXT for compatibility with PowerSync raw tables + Room @ColumnTypeConverter.

create table if not exists public.user_profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  profile_type text not null check (profile_type in ('CAREGIVER', 'AUTONOMOUS')),
  name text not null,
  phone text not null,
  sos_phone text,
  caregiver_code text unique,
  fcm_token text,
  fall_detection_enabled boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.patients (
  id uuid primary key default gen_random_uuid(),
  caregiver_id uuid not null references auth.users(id) on delete cascade,
  patient_auth_id uuid unique references auth.users(id) on delete set null,
  patient_code text unique,
  name text not null,
  age int not null default 0,
  address text not null default '',
  phone text not null default '',
  fall_detection_enabled boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.medications (
  id uuid primary key default gen_random_uuid(),
  patient_id uuid not null references public.patients(id) on delete cascade,
  name text not null,
  dosage text not null,
  schedules text not null default '[]', -- JSON array of HH:mm strings e.g. '["08:00","20:00"]'
  current_stock int not null default 0,
  minimum_stock int not null default 0,
  is_active boolean not null default true,
  unique (id, patient_id)
);

-- Daily dose logs (lazy log-on-take with deterministic client UUID per medication/date/time)
create table if not exists public.doses (
  id uuid primary key default gen_random_uuid(),
  patient_id uuid not null references public.patients(id) on delete cascade,
  medication_id uuid not null,
  dose_date text not null,              -- YYYY-MM-DD
  scheduled_time text not null,         -- HH:mm
  taken boolean not null default true,
  taken_at timestamptz,
  created_at timestamptz not null default now(),
  unique (medication_id, dose_date, scheduled_time),
  foreign key (medication_id, patient_id) references public.medications(id, patient_id) on delete cascade
);

create table if not exists public.appointments (
  id uuid primary key default gen_random_uuid(),
  patient_id uuid not null references public.patients(id) on delete cascade,
  specialty text not null,
  date text not null,       -- e.g. "24/11/2026"
  short_date text not null, -- e.g. "24 Nov"
  time text not null,       -- e.g. "10:30"
  location text not null,
  notes text
);

create table if not exists public.blood_pressure_records (
  id uuid primary key default gen_random_uuid(),
  patient_id uuid not null references public.patients(id) on delete cascade,
  recorded_label text not null, -- e.g. "20 Nov 2026, 09:15"
  systolic int not null,
  diastolic int not null,
  recorded_at timestamptz not null default now()
);

create table if not exists public.alerts (
  id uuid primary key default gen_random_uuid(),
  patient_id uuid not null references public.patients(id) on delete cascade,
  type text not null check (type in ('LOW_STOCK', 'MISSED_DOSE', 'SOS', 'BP_CRISIS')),
  title text not null,
  description text not null,
  time_label text not null,
  latitude double precision,
  longitude double precision,
  resolved boolean not null default false,
  created_at timestamptz not null default now()
);

-- Internal rate-limiting tables for 6-digit code linking (not exposed to Data API or PowerSync)
create table if not exists public.link_attempts (
  user_id uuid primary key,
  failures int not null default 0,
  blocked_until timestamptz
);

create table if not exists public.link_code_attempts (
  code text primary key,
  failures int not null default 0,
  blocked_until timestamptz
);

-- Server-only ledger tracking whether a taken dose actually decremented medication stock
create table if not exists public.dose_stock_ledger (
  dose_id uuid primary key references public.doses(id) on delete cascade
);

-- Indexes for fast FK joins, cascades, and RLS lookups
create index if not exists idx_patients_caregiver on public.patients(caregiver_id);
create index if not exists idx_patients_patient_auth on public.patients(patient_auth_id);
create index if not exists idx_medications_patient on public.medications(patient_id);
create index if not exists idx_doses_patient on public.doses(patient_id);
create index if not exists idx_doses_medication_date on public.doses(medication_id, dose_date);
create index if not exists idx_appointments_patient on public.appointments(patient_id);
create index if not exists idx_blood_pressure_patient on public.blood_pressure_records(patient_id);
create index if not exists idx_alerts_patient on public.alerts(patient_id);

-- 2. ROW LEVEL SECURITY (RLS)
alter table public.user_profiles enable row level security;
alter table public.patients enable row level security;
alter table public.medications enable row level security;
alter table public.doses enable row level security;
alter table public.appointments enable row level security;
alter table public.blood_pressure_records enable row level security;
alter table public.alerts enable row level security;
alter table public.link_attempts enable row level security;
alter table public.link_code_attempts enable row level security;
alter table public.dose_stock_ledger enable row level security;

create schema if not exists private;
revoke all on schema private from public, anon;
grant usage on schema private to authenticated;

create or replace function private.has_patient_access(target_patient_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.patients p
    where p.id = target_patient_id
      and (p.caregiver_id = (select auth.uid()) or p.patient_auth_id = (select auth.uid()))
  );
$$;

revoke all on function private.has_patient_access(uuid) from public, anon;
grant execute on function private.has_patient_access(uuid) to authenticated;

-- `user_profiles`: non-anonymous authenticated owners only
create policy "Users manage own profile"
  on public.user_profiles for all
  to authenticated
  using (
    id = (select auth.uid())
    and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
  )
  with check (
    id = (select auth.uid())
    and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
  );

-- `patients`: single SELECT policy + non-anonymous caregiver write policies
create policy "Read accessible patients"
  on public.patients for select
  to authenticated
  using (caregiver_id = (select auth.uid()) or patient_auth_id = (select auth.uid()));

create policy "Caregiver inserts patients"
  on public.patients for insert
  to authenticated
  with check (
    caregiver_id = (select auth.uid())
    and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
  );

create policy "Caregiver updates patients"
  on public.patients for update
  to authenticated
  using (
    caregiver_id = (select auth.uid())
    and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
  )
  with check (
    caregiver_id = (select auth.uid())
    and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
  );

create policy "Caregiver deletes patients"
  on public.patients for delete
  to authenticated
  using (
    caregiver_id = (select auth.uid())
    and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
  );

-- `medications` and `appointments`: dependent patients have read-only access
create policy "Read accessible medications"
  on public.medications for select
  to authenticated
  using ((select private.has_patient_access(patient_id)));

create policy "Caregiver inserts medications"
  on public.medications for insert
  to authenticated
  with check (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Caregiver updates medications"
  on public.medications for update
  to authenticated
  using (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  )
  with check (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Caregiver deletes medications"
  on public.medications for delete
  to authenticated
  using (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Read patient doses"
  on public.doses for select
  to authenticated
  using ((select private.has_patient_access(patient_id)));

create policy "Insert patient doses"
  on public.doses for insert
  to authenticated
  with check ((select private.has_patient_access(patient_id)));

create policy "Update patient doses"
  on public.doses for update
  to authenticated
  using ((select private.has_patient_access(patient_id)))
  with check ((select private.has_patient_access(patient_id)));

create policy "Caregiver deletes doses"
  on public.doses for delete
  to authenticated
  using (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Read accessible appointments"
  on public.appointments for select
  to authenticated
  using ((select private.has_patient_access(patient_id)));

create policy "Caregiver inserts appointments"
  on public.appointments for insert
  to authenticated
  with check (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Caregiver updates appointments"
  on public.appointments for update
  to authenticated
  using (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  )
  with check (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Caregiver deletes appointments"
  on public.appointments for delete
  to authenticated
  using (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Read blood pressure records"
  on public.blood_pressure_records for select
  to authenticated
  using ((select private.has_patient_access(patient_id)));

create policy "Insert blood pressure records"
  on public.blood_pressure_records for insert
  to authenticated
  with check ((select private.has_patient_access(patient_id)));

create policy "Caregiver deletes blood pressure records"
  on public.blood_pressure_records for delete
  to authenticated
  using (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Read alerts"
  on public.alerts for select
  to authenticated
  using ((select private.has_patient_access(patient_id)));

create policy "Insert alerts"
  on public.alerts for insert
  to authenticated
  with check (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and (
          (p.caregiver_id = (select auth.uid())
           and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false)
          or (p.patient_auth_id = (select auth.uid())
              and type in ('SOS', 'MISSED_DOSE', 'BP_CRISIS')
              and resolved = false)
        )
    )
  );

create policy "Caregiver updates alerts"
  on public.alerts for update
  to authenticated
  using (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  )
  with check (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

create policy "Caregiver deletes alerts"
  on public.alerts for delete
  to authenticated
  using (
    exists (
      select 1 from public.patients p
      where p.id = patient_id
        and p.caregiver_id = (select auth.uid())
        and coalesce(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    )
  );

-- 3. STOCK SYNC TRIGGER & SOS PUSH TRIGGER
create or replace function public.sync_stock_on_dose()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
  if (tg_op = 'INSERT' and new.taken = true) or
     (tg_op = 'UPDATE' and coalesce(old.taken, false) = false and new.taken = true) then
    update public.medications
       set current_stock = current_stock - 1
     where id = new.medication_id
       and current_stock > 0;
    if found then
      insert into public.dose_stock_ledger(dose_id)
      values (new.id)
      on conflict do nothing;
    end if;
  elsif (tg_op = 'UPDATE' and old.taken = true and new.taken = false) or
        (tg_op = 'DELETE' and old.taken = true) then
    delete from public.dose_stock_ledger
     where dose_id = old.id;
    if found then
      update public.medications
         set current_stock = current_stock + 1
       where id = coalesce(new.medication_id, old.medication_id);
    end if;
  end if;
  return coalesce(new, old);
end;
$$;

revoke all on function public.sync_stock_on_dose() from public, anon, authenticated;

create trigger trg_sync_stock_on_dose
  after insert or update of taken on public.doses
  for each row execute function public.sync_stock_on_dose();

create trigger trg_sync_stock_on_dose_delete
  before delete on public.doses
  for each row execute function public.sync_stock_on_dose();

create or replace function public.notify_sos_alert()
returns trigger
language plpgsql
security definer
set search_path = public, extensions, vault, pg_temp
as $$
declare
  v_secret text;
  v_headers jsonb;
begin
  select decrypted_secret into v_secret
    from vault.decrypted_secrets
   where name = 'sos_webhook_secret'
   limit 1;

  if v_secret is null then
    return new;
  end if;

  v_headers := jsonb_build_object(
    'Content-Type', 'application/json',
    'x-webhook-secret', v_secret
  );

  perform net.http_post(
    url := 'https://pkzvlpynpzohvyhhhrqd.supabase.co/functions/v1/send-sos-push',
    headers := v_headers,
    body := jsonb_build_object(
      'type', 'INSERT',
      'table', 'alerts',
      'schema', 'public',
      'record', to_jsonb(new)
    ),
    timeout_milliseconds := 5000
  );
  return new;
exception when others then
  return new;
end;
$$;

revoke all on function public.notify_sos_alert() from public, anon, authenticated;

create trigger trg_notify_sos_alert
  after insert on public.alerts
  for each row
  when (new.type in ('SOS', 'MISSED_DOSE', 'BP_CRISIS') and new.resolved = false)
  execute function public.notify_sos_alert();

-- 4. RPC FOR DEPENDENT PATIENT 6-DIGIT CODE LINKING
create or replace function public.link_patient(p_code text)
returns uuid
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_uid uuid := (select auth.uid());
  v_code text := trim(coalesce(p_code, ''));
  v_patient_id uuid;
  v_user_blocked_until timestamptz;
  v_code_blocked_until timestamptz;
  v_global_blocked_until timestamptz;
begin
  if v_uid is null then
    raise exception 'Sessão Supabase necessária.';
  end if;

  if exists (select 1 from public.user_profiles up where up.id = v_uid) then
    raise exception 'Código inválido ou indisponível.';
  end if;

  select blocked_until into v_user_blocked_until
    from public.link_attempts
   where user_id = v_uid;

  if v_user_blocked_until is not null and v_user_blocked_until > now() then
    raise exception 'Demasiadas tentativas. Tente novamente mais tarde.' using errcode = 'P0429';
  end if;

  select blocked_until into v_global_blocked_until
    from public.link_code_attempts
   where code = '__GLOBAL__';

  if v_global_blocked_until is not null and v_global_blocked_until > now() then
    raise exception 'Demasiadas tentativas. Tente novamente mais tarde.' using errcode = 'P0429';
  end if;

  if v_code ~ '^\d{6}$' then
    select blocked_until into v_code_blocked_until
      from public.link_code_attempts
     where code = v_code;

    if v_code_blocked_until is not null and v_code_blocked_until > now() then
      raise exception 'Demasiadas tentativas. Tente novamente mais tarde.' using errcode = 'P0429';
    end if;

    select p.id into v_patient_id
      from public.patients p
     where p.patient_code = v_code
       and (p.patient_auth_id is null or p.patient_auth_id = v_uid)
     limit 1
       for update;
  end if;

  if v_patient_id is null then
    insert into public.link_attempts(user_id, failures, blocked_until)
    values (v_uid, 1, null)
    on conflict (user_id) do update
      set failures = case
            when public.link_attempts.blocked_until is not null
             and public.link_attempts.blocked_until <= now() then 1
            else public.link_attempts.failures + 1
          end,
          blocked_until = case
            when (case
                    when public.link_attempts.blocked_until is not null
                     and public.link_attempts.blocked_until <= now() then 1
                    else public.link_attempts.failures + 1
                  end) >= 5 then now() + interval '15 minutes'
            else null
          end;

    insert into public.link_code_attempts(code, failures, blocked_until)
    values ('__GLOBAL__', 1, null)
    on conflict (code) do update
      set failures = case
            when public.link_code_attempts.blocked_until is not null
             and public.link_code_attempts.blocked_until <= now() then 1
            else public.link_code_attempts.failures + 1
          end,
          blocked_until = case
            when (case
                    when public.link_code_attempts.blocked_until is not null
                     and public.link_code_attempts.blocked_until <= now() then 1
                    else public.link_code_attempts.failures + 1
                  end) >= 20 then now() + interval '15 minutes'
            else null
          end;

    if v_code ~ '^\d{6}$' then
      insert into public.link_code_attempts(code, failures, blocked_until)
      values (v_code, 1, null)
      on conflict (code) do update
        set failures = case
              when public.link_code_attempts.blocked_until is not null
               and public.link_code_attempts.blocked_until <= now() then 1
              else public.link_code_attempts.failures + 1
            end,
            blocked_until = case
              when (case
                      when public.link_code_attempts.blocked_until is not null
                       and public.link_code_attempts.blocked_until <= now() then 1
                      else public.link_code_attempts.failures + 1
                    end) >= 10 then now() + interval '15 minutes'
              else null
            end;
    end if;

    return null;
  end if;

  -- Clear any prior patient row bound to this anonymous session before claiming the new one.
  update public.patients
     set patient_auth_id = null
   where patient_auth_id = v_uid
     and id <> v_patient_id;

  update public.patients
     set patient_auth_id = v_uid
   where id = v_patient_id
     and (patient_auth_id is null or patient_auth_id = v_uid);

  if not found then
    return null;
  end if;

  delete from public.link_attempts
   where user_id = v_uid;

  delete from public.link_code_attempts
   where code = v_code;

  return v_patient_id;
end;
$$;

revoke all on function public.link_patient(text) from public, anon;
grant execute on function public.link_patient(text) to authenticated;

create or replace function public.unlink_patient()
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_uid uuid := (select auth.uid());
begin
  if v_uid is null then
    return;
  end if;

  update public.patients
     set patient_auth_id = null
   where patient_auth_id = v_uid;

  delete from public.link_attempts
   where user_id = v_uid;

  delete from auth.users
   where id = v_uid
     and is_anonymous is true;
end;
$$;

revoke all on function public.unlink_patient() from public, anon;
grant execute on function public.unlink_patient() to authenticated;

create or replace function public.verify_caregiver_code(p_code text)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_uid uuid := (select auth.uid());
  v_code text := trim(coalesce(p_code, ''));
  v_user_blocked_until timestamptz;
  v_matched boolean := false;
begin
  if v_uid is null then
    raise exception 'Sessão Supabase necessária.';
  end if;

  select blocked_until into v_user_blocked_until
    from public.link_attempts
   where user_id = v_uid;

  if v_user_blocked_until is not null and v_user_blocked_until > now() then
    raise exception 'Demasiadas tentativas. Tente novamente mais tarde.' using errcode = 'P0429';
  end if;

  if v_code ~ '^\d{6}$' then
    select exists (
      select 1
        from public.patients p
        join public.user_profiles u on u.id = p.caregiver_id
       where p.patient_auth_id = v_uid
         and u.caregiver_code = v_code
    ) into v_matched;
  end if;

  if v_matched then
    delete from public.link_attempts
     where user_id = v_uid;
    return true;
  end if;

  insert into public.link_attempts(user_id, failures, blocked_until)
  values (v_uid, 1, null)
  on conflict (user_id) do update
    set failures = case
          when public.link_attempts.blocked_until is not null
           and public.link_attempts.blocked_until <= now() then 1
          else public.link_attempts.failures + 1
        end,
        blocked_until = case
          when (case
                  when public.link_attempts.blocked_until is not null
                   and public.link_attempts.blocked_until <= now() then 1
                  else public.link_attempts.failures + 1
                end) >= 5 then now() + interval '15 minutes'
          else null
        end;

  return false;
end;
$$;

revoke all on function public.verify_caregiver_code(text) from public, anon;
grant execute on function public.verify_caregiver_code(text) to authenticated;

revoke all on table public.link_attempts, public.link_code_attempts, public.dose_stock_ledger from public, anon, authenticated;
revoke all on all tables in schema public from public, anon;
revoke truncate, references, trigger on all tables in schema public from authenticated;

-- 5. POWERSYNC PUBLICATION
do $$
begin
  if not exists (select 1 from pg_publication where pubname = 'powersync') then
    create publication powersync for table
      public.user_profiles,
      public.patients,
      public.medications,
      public.doses,
      public.appointments,
      public.blood_pressure_records,
      public.alerts;
  end if;
end
$$;

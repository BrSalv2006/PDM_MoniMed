-- MoniMed - Supabase PostgreSQL Schema, RLS, RPC e Publicação PowerSync
-- Executar no SQL Editor do projeto Supabase.

-- 1. TABELAS
-- Nota: UUIDs são usados como PK para permitir inserções offline no PowerSync.
-- `horarios` é guardado como JSONB/TEXT compatível com PowerSync raw tables + Room TypeConverter.

create table if not exists public.utentes (
  id uuid primary key default gen_random_uuid(),
  cuidador_id uuid not null references auth.users(id) on delete cascade,
  utente_auth_id uuid unique references auth.users(id) on delete set null,
  codigo_utente text not null unique,
  nome text not null,
  telefone_sos text not null,
  detecao_quedas_ativa boolean not null default true,
  criado_em timestamptz not null default now()
);

create table if not exists public.medicamentos (
  id uuid primary key default gen_random_uuid(),
  utente_id uuid not null references public.utentes(id) on delete cascade,
  nome text not null,
  dose text not null,
  horarios text not null default '[]', -- JSON array de horas ex: '["08:00","20:00"]'
  stock_atual int not null default 0,
  stock_minimo int not null default 0,
  foto_uri text,
  tomado_hoje boolean not null default false
);

create table if not exists public.consultas (
  id uuid primary key default gen_random_uuid(),
  utente_id uuid not null references public.utentes(id) on delete cascade,
  especialidade text not null,
  data text not null,       -- Ex: "24/11/2026"
  data_curta text not null, -- Ex: "24 Nov"
  hora text not null,       -- Ex: "10:30"
  local text not null
);

create table if not exists public.registos_tensao (
  id uuid primary key default gen_random_uuid(),
  utente_id uuid not null references public.utentes(id) on delete cascade,
  data_hora text not null,  -- Ex: "20 Nov 2026, 09:15"
  maxima int not null,
  minima int not null,
  registado_em timestamptz not null default now()
);

create table if not exists public.alertas (
  id uuid primary key default gen_random_uuid(),
  utente_id uuid not null references public.utentes(id) on delete cascade,
  tipo text not null check (tipo in ('STOCK_BAIXO', 'TOMA_ATRASO', 'SOS')),
  titulo text not null,
  descricao text not null,
  hora text not null,
  criado_em timestamptz not null default now()
);

-- Índices para queries e RLS rápidos
create index if not exists idx_utentes_cuidador on public.utentes(cuidador_id);
create index if not exists idx_utentes_utente_auth on public.utentes(utente_auth_id);
create index if not exists idx_medicamentos_utente on public.medicamentos(utente_id);
create index if not exists idx_consultas_utente on public.consultas(utente_id);
create index if not exists idx_tensao_utente on public.registos_tensao(utente_id);
create index if not exists idx_alertas_utente on public.alertas(utente_id);

-- 2. ROW LEVEL SECURITY (RLS)
alter table public.utentes enable row level security;
alter table public.medicamentos enable row level security;
alter table public.consultas enable row level security;
alter table public.registos_tensao enable row level security;
alter table public.alertas enable row level security;

-- Helper: devolve true se o utilizador autenticado é o cuidador OU o utente associado
create or replace function public.tem_acesso_utente(target_utente_id uuid)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1 from public.utentes u
    where u.id = target_utente_id
      and (u.cuidador_id = auth.uid() or u.utente_auth_id = auth.uid())
  );
$$;

-- Políticas para `utentes`
create policy "Cuidador gere os seus utentes"
  on public.utentes for all
  using (cuidador_id = auth.uid())
  with check (cuidador_id = auth.uid());

create policy "Utente vê o seu perfil"
  on public.utentes for select
  using (utente_auth_id = auth.uid());

-- Políticas para tabelas filhas (acesso igual para Cuidador e Utente vinculado)
create policy "Acesso medicamentos"
  on public.medicamentos for all
  using (public.tem_acesso_utente(utente_id))
  with check (public.tem_acesso_utente(utente_id));

create policy "Acesso consultas"
  on public.consultas for all
  using (public.tem_acesso_utente(utente_id))
  with check (public.tem_acesso_utente(utente_id));

create policy "Acesso registos_tensao"
  on public.registos_tensao for all
  using (public.tem_acesso_utente(utente_id))
  with check (public.tem_acesso_utente(utente_id));

create policy "Acesso alertas"
  on public.alertas for all
  using (public.tem_acesso_utente(utente_id))
  with check (public.tem_acesso_utente(utente_id));

-- 3. RPC PARA LOGIN DO UTENTE POR CÓDIGO DE 6 DÍGITOS
-- O dispositivo do Utente faz signInAnonymously() e depois chama esta função.
create or replace function public.vincular_utente(p_codigo text)
returns uuid
language plpgsql
security definer
set search_path = public
as $$
declare
  v_utente_id uuid;
begin
  if auth.uid() is null then
    raise exception 'Sessão Supabase necessária (usar signInAnonymously).';
  end if;

  update public.utentes
     set utente_auth_id = auth.uid()
   where codigo_utente = trim(p_codigo)
  returning id into v_utente_id;

  if v_utente_id is null then
    raise exception 'Código de utente inválido.';
  end if;

  return v_utente_id;
end;
$$;

grant execute on function public.vincular_utente(text) to authenticated;

-- 4. PUBLICAÇÃO POWERSYNC
-- Necessário para o serviço PowerSync replicar alterações do Postgres.
do $$
begin
  if not exists (select 1 from pg_publication where pubname = 'powersync') then
    create publication powersync for table
      public.utentes,
      public.medicamentos,
      public.consultas,
      public.registos_tensao,
      public.alertas;
  end if;
end
$$;

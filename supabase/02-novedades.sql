-- Esposas: lo nuevo (estado, pregunta del día y zona horaria)
-- Pegalo entero en SQL Editor > New query y tocá Run. Se puede correr más de una vez sin romper nada.

-- El estado rápido de cada una ("trabajando", "durmiendo"...)
create table if not exists public.estados (
  autora text primary key check (autora in ('luli', 'yeye')),
  estado text not null,
  cambiado timestamptz not null default now()
);

-- Las respuestas a la pregunta del día (una por persona por día)
create table if not exists public.respuestas (
  dia date not null,
  autora text not null check (autora in ('luli', 'yeye')),
  texto text not null check (char_length(texto) <= 80),
  creada timestamptz not null default now(),
  primary key (dia, autora)
);

-- La zona horaria de cada una, para mostrar qué hora es en la casa de la otra
insert into public.ajustes (clave, valor) values ('zona_luli', null), ('zona_yeye', null)
on conflict (clave) do nothing;

-- Cerradas para todos, menos para la función
alter table public.estados enable row level security;
alter table public.respuestas enable row level security;
grant select, insert, update, delete on public.estados, public.respuestas to service_role;

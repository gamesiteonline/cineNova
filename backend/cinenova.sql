create table public.profiles (
 id uuid primary key references auth.users on delete cascade default auth.uid(),
 display_name text not null check(length(trim(display_name)) between 1 and 48),
 avatar text check(length(avatar)<90000 and avatar ~ '^/9j/[A-Za-z0-9+/=]+$'),
 updated_at timestamptz default now() not null
);
create table public.films (id text primary key, info jsonb not null, media text not null, quality int not null, size_bytes bigint not null, digest text not null, visible boolean default true not null);
alter table public.profiles enable row level security;
alter table public.films enable row level security;
revoke all on public.profiles,public.films from anon,authenticated;
grant select on public.profiles, public.films to anon,authenticated;
grant insert(id,display_name,avatar),update(display_name,avatar),delete on public.profiles to authenticated;
grant update(visible) on public.films to authenticated;
create function public.cinema_admin() returns boolean language sql stable security definer set search_path='' as $$
 select exists(select 1 from auth.users u join auth.sessions s on s.user_id=u.id where u.id=auth.uid() and s.id::text=auth.jwt()->>'session_id' and u.email_confirmed_at is not null and lower(u.email) in ('12345678demox@gmail.com','gamesiteonlinetz@gmail.com') and u.deleted_at is null and (u.banned_until is null or u.banned_until<now()))
$$;
revoke all on function public.cinema_admin() from public;
grant execute on function public.cinema_admin() to authenticated,anon;
create policy read_profiles on public.profiles for select using(true);
create policy publish on public.profiles for insert to authenticated with check(id=auth.uid());
create policy edit on public.profiles for update to authenticated using(id=auth.uid()) with check(id=auth.uid());
create policy remove on public.profiles for delete to authenticated using(id=auth.uid() or public.cinema_admin());
create policy browse on public.films for select using(visible or public.cinema_admin());
create policy moderate on public.films for update to authenticated using(public.cinema_admin()) with check(public.cinema_admin());

create or replace function public.cinema_search(term text default '', season_parent text default '', page_number integer default 1)
returns jsonb language sql stable security invoker set search_path='' as $$
with matches as (
 select info from public.films
 where visible and (
   (season_parent='' and info->>'type' in ('movie','series'))
   or (season_parent<>'' and info->>'type'='episode' and info->>'seriesId'=season_parent)
 ) and (trim(term)='' or strpos(lower(concat_ws(' ',info->>'title',info->>'original',info->>'year',info->>'genres',info->>'cast',info->>'aliases',info->>'director')),lower(left(trim(term),120)))>0)
 order by (info->>'season')::int nulls last,(info->>'episode')::int nulls last,id
 limit 31 offset ((greatest(1,least(page_number,10000))-1)*30)
)
select jsonb_build_object('items',coalesce((select jsonb_agg(info) from (select info from matches limit 30) t),'[]'::jsonb),'more',(select count(*)>30 from matches))
$$;
revoke all on function public.cinema_search(text,text,integer) from public;
grant execute on function public.cinema_search(text,text,integer) to anon,authenticated;

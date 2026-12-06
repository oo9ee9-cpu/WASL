-- Expose only the explicitly projected privacy fields; do not expose the full settings JSON.
create or replace view public.user_privacy_public with (security_barrier=true) as
select user_id,
       data->>'vis_last_seen' as vis_last_seen,
       data->>'vis_online' as vis_online,
       data->>'hide_typing' as hide_typing,
       data->>'hide_read_receipts' as hide_read_receipts,
       data->>'who_add_groups' as who_add_groups,
       data->>'who_message_first' as who_message_first,
       data->>'away_on' as away_on,
       data->>'away_message' as away_message
from public.user_settings;
grant select on public.user_privacy_public to authenticated;

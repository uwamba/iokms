-- Development data: two departments and one knowledge type each, so the web app has something to
-- work with. Safe to run more than once (fixed ids, ON CONFLICT DO NOTHING).
--
--   PGPASSWORD=iokms psql -h 127.0.0.1 -U iokms -d iokms -f scripts/dev-seed.sql
--
-- Users are recorded at their first sign-in. To place the dev users (alice, bob) in IT afterwards:
--   PGPASSWORD=iokms psql -h 127.0.0.1 -U iokms -d iokms -v ON_ERROR_STOP=1 \
--     -c "UPDATE app_user SET department_id = '00000000-0000-4000-8000-0000000000d1',
--         clearance = 'CONFIDENTIAL' WHERE display_name IN ('Alice Uwase', 'Bob Mugisha')"

INSERT INTO department (id, name, description) VALUES
    ('00000000-0000-4000-8000-0000000000d1', 'IT', 'Information technology'),
    ('00000000-0000-4000-8000-0000000000d2', 'HR', 'Human resources')
ON CONFLICT DO NOTHING;

-- The spec's own example (D2 §3): a disaster-recovery runbook with typed fields
INSERT INTO knowledge_type (id, department_id, name, review_cycle_days, field_schema) VALUES
    ('00000000-0000-4000-8000-0000000000a1', '00000000-0000-4000-8000-0000000000d1',
     'Disaster recovery', 180,
     '[{"key": "system", "label": "System", "type": "TEXT", "required": true, "choices": []},
       {"key": "recovery_time_hours", "label": "Recovery time (hours)", "type": "NUMBER",
        "required": true, "choices": []},
       {"key": "last_tested", "label": "Last tested", "type": "DATE", "required": false,
        "choices": []},
       {"key": "tier", "label": "Tier", "type": "CHOICE", "required": false,
        "choices": ["Gold", "Silver", "Bronze"]},
       {"key": "runbook_link", "label": "Runbook link", "type": "LINK", "required": false,
        "choices": []}]'),
    ('00000000-0000-4000-8000-0000000000a2', '00000000-0000-4000-8000-0000000000d2',
     'Policy', 365,
     '[{"key": "effective_from", "label": "Effective from", "type": "DATE", "required": true,
        "choices": []}]')
ON CONFLICT DO NOTHING;

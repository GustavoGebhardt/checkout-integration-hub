-- Keep the 29 Dec demo records earlier than a morning walkthrough in São Paulo.

UPDATE leads SET created_at = '2026-12-29T03:10:00Z' WHERE id = '33333333-3333-3333-3333-333333333315';

UPDATE orders SET created_at = '2026-12-29T03:18:00Z', paid_at = '2026-12-29T03:21:05Z'
WHERE id = '44444444-4444-4444-4444-444444444415';

UPDATE payments SET created_at = '2026-12-29T03:18:00Z', updated_at = '2026-12-29T03:21:05Z', pix_expires_at = '2026-12-29T03:48:00Z'
WHERE id = '55555555-5555-5555-5555-555555555515';

UPDATE integration_events
SET created_at = '2026-12-29T03:10:02Z', updated_at = '2026-12-29T03:10:05Z', completed_at = '2026-12-29T03:10:05Z'
WHERE id = '66666666-6666-6666-6666-666666666626';

UPDATE integration_events
SET created_at = '2026-12-29T03:21:06Z', updated_at = '2026-12-29T03:21:12Z', next_attempt_at = '2026-12-29T06:00:00Z'
WHERE id = '66666666-6666-6666-6666-666666666627';

UPDATE integration_attempts
SET started_at = '2026-12-29T03:21:07Z', finished_at = '2026-12-29T03:21:12Z'
WHERE id = '77777777-7777-7777-7777-777777777713';

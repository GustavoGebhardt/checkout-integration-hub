-- 02:00 UTC is still the previous evening in America/Sao_Paulo.
UPDATE integration_events
SET created_at = '2026-12-29T03:30:00Z', updated_at = '2026-12-29T03:30:04Z', completed_at = '2026-12-29T03:30:04Z'
WHERE id = '66666666-6666-6666-6666-666666666730';

UPDATE integration_events
SET created_at = '2026-12-29T03:42:00Z', updated_at = '2026-12-29T03:42:05Z', completed_at = '2026-12-29T03:42:05Z'
WHERE id = '66666666-6666-6666-6666-666666666731';

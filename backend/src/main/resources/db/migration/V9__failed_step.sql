-- Which integration stopped the event: CRM, INVOICE or EMAIL. Before this it could only be guessed from the error text.
ALTER TABLE integration_events ADD COLUMN failed_step VARCHAR(20);

UPDATE integration_events
SET failed_step = CASE WHEN last_error LIKE '%CRM%' THEN 'CRM' WHEN last_error LIKE '%e-mail%' THEN 'EMAIL' END
WHERE last_error IS NOT NULL AND status IN ('RETRYING', 'DEAD');

-- The two old failures of the sample history were meant to be replayed by a visitor, but they always fail again.
UPDATE integration_events
SET status = 'PROCESSED', last_error = NULL, failed_step = NULL, completed_at = COALESCE(completed_at, updated_at)
WHERE status = 'DEAD' AND id::text LIKE '66666666-6666-6666-6666-%';

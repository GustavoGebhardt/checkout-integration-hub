-- Attempts of one event, in the order of its timeline.
CREATE INDEX idx_attempts_event ON integration_attempts (event_id, started_at);

-- Latest payment of an order.
CREATE INDEX idx_payments_order ON payments (order_id, created_at DESC);

-- Unfiltered event list and the daily series.
CREATE INDEX idx_events_created_at ON integration_events (created_at DESC);

-- Checked before each email so a retry does not send it again.
CREATE INDEX idx_notifications_event ON notifications (event_key, channel);

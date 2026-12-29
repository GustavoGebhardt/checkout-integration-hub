-- Fictional demo records for local exploration. Not real customers.

INSERT INTO users (id, email, password_hash, display_name, role, created_at) VALUES
('11111111-1111-1111-1111-111111111111', 'operacao@aurora.demo', '$2a$10$taNO4yQhKWL42qFEbt72c.rKDYlA.juP51aK7KylbM2do7MXsURoG', 'Operação Aurora', 'OPERATOR', '2026-12-01T12:00:00Z');

INSERT INTO offers (id, slug, name, headline, description, price_cents, currency, active) VALUES
('22222222-2222-2222-2222-222222222222', 'integracoes-confiaveis', 'Integrações Confiáveis', 'Do checkout ao evento processado, sem perder o pagamento no caminho.', 'Curso digital fictício sobre checkout, webhooks assinados, idempotência, fila e reprocessamento. O conteúdo da página descreve o programa; não há promessa de resultado comercial.', 49700, 'BRL', TRUE);

INSERT INTO leads (id, name, email, phone, source, consent, created_at) VALUES
('33333333-3333-3333-3333-333333333301', 'Lia Monteiro', 'lia.monteiro@example.com', '11900001001', 'sales-page', TRUE, '2026-12-20T14:10:00Z'),
('33333333-3333-3333-3333-333333333302', 'Caio Ribeiro', 'caio.ribeiro@example.com', '21900001002', 'sales-page', TRUE, '2026-12-21T09:22:00Z'),
('33333333-3333-3333-3333-333333333303', 'Helena Prado', 'helena.prado@example.com', NULL, 'sales-page', TRUE, '2026-12-22T18:05:00Z'),
('33333333-3333-3333-3333-333333333304', 'Rafael Nunes', 'rafael.nunes@example.com', '31900001004', 'sales-page', TRUE, '2026-12-23T11:40:00Z'),
('33333333-3333-3333-3333-333333333305', 'Marina Lopes', 'marina.lopes@example.com', '41900001005', 'sales-page', TRUE, '2026-12-24T16:18:00Z');

INSERT INTO orders (id, public_code, offer_id, customer_name, customer_email, customer_document, amount_cents, currency, status, payment_method, demo_scenario, created_at, paid_at) VALUES
('44444444-4444-4444-4444-444444444401', 'AURORA01', '22222222-2222-2222-2222-222222222222', 'Lia Monteiro', 'lia.monteiro@example.com', '00000000191', 49700, 'BRL', 'PAID', 'CARD', 'SUCCESS', '2026-12-20T15:02:00Z', '2026-12-20T15:02:08Z'),
('44444444-4444-4444-4444-444444444402', 'AURORA02', '22222222-2222-2222-2222-222222222222', 'Caio Ribeiro', 'caio.ribeiro@example.com', '00000000272', 49700, 'BRL', 'PAID', 'PIX', 'SUCCESS', '2026-12-21T10:11:00Z', '2026-12-21T10:14:40Z'),
('44444444-4444-4444-4444-444444444403', 'AURORA03', '22222222-2222-2222-2222-222222222222', 'Helena Prado', 'helena.prado@example.com', NULL, 49700, 'BRL', 'PENDING', 'PIX', 'SUCCESS', '2026-12-28T19:30:00Z', NULL),
('44444444-4444-4444-4444-444444444404', 'AURORA04', '22222222-2222-2222-2222-222222222222', 'Rafael Nunes', 'rafael.nunes@example.com', '00000000434', 49700, 'BRL', 'PAID', 'CARD', 'TRANSIENT_FAILURE', '2026-12-26T13:00:00Z', '2026-12-26T13:00:12Z'),
('44444444-4444-4444-4444-444444444405', 'AURORA05', '22222222-2222-2222-2222-222222222222', 'Marina Lopes', 'marina.lopes@example.com', '00000000515', 49700, 'BRL', 'PAID', 'PIX', 'PERMANENT_FAILURE', '2026-12-27T08:45:00Z', '2026-12-27T08:47:02Z');

INSERT INTO payments (id, order_id, provider, provider_ref, method, status, amount_cents, pix_copy_paste, pix_expires_at, card_brand, card_last4, created_at, updated_at) VALUES
('55555555-5555-5555-5555-555555555501', '44444444-4444-4444-4444-444444444401', 'sandbox', 'sbx_seed_01', 'CARD', 'PAID', 49700, NULL, NULL, 'visa', '4242', '2026-12-20T15:02:00Z', '2026-12-20T15:02:08Z'),
('55555555-5555-5555-5555-555555555502', '44444444-4444-4444-4444-444444444402', 'sandbox', 'pix_seed_02', 'PIX', 'PAID', 49700, '00020126SEEDPIXAURORA02', '2026-12-21T10:41:00Z', NULL, NULL, '2026-12-21T10:11:00Z', '2026-12-21T10:14:40Z'),
('55555555-5555-5555-5555-555555555503', '44444444-4444-4444-4444-444444444403', 'sandbox', 'pix_seed_03', 'PIX', 'PENDING', 49700, '00020126SEEDPIXAURORA03', '2026-12-28T20:00:00Z', NULL, NULL, '2026-12-28T19:30:00Z', '2026-12-28T19:30:00Z'),
('55555555-5555-5555-5555-555555555504', '44444444-4444-4444-4444-444444444404', 'sandbox', 'sbx_seed_04', 'CARD', 'PAID', 49700, NULL, NULL, 'mastercard', '4444', '2026-12-26T13:00:00Z', '2026-12-26T13:00:12Z'),
('55555555-5555-5555-5555-555555555505', '44444444-4444-4444-4444-444444444405', 'sandbox', 'pix_seed_05', 'PIX', 'PAID', 49700, '00020126SEEDPIXAURORA05', '2026-12-27T09:15:00Z', NULL, NULL, '2026-12-27T08:45:00Z', '2026-12-27T08:47:02Z');

INSERT INTO integration_events (id, event_key, event_type, status, payload, correlation_id, attempt_count, max_attempts, next_attempt_at, last_error, created_at, updated_at, completed_at) VALUES
('66666666-6666-6666-6666-666666666601', 'lead.captured:33333333-3333-3333-3333-333333333301', 'lead.captured', 'PROCESSED', '{"leadId":"33333333-3333-3333-3333-333333333301","name":"Lia Monteiro","email":"lia.monteiro@example.com","demoScenario":"SUCCESS"}', '33333333-3333-3333-3333-333333333301', 1, 5, NULL, NULL, '2026-12-20T14:10:01Z', '2026-12-20T14:10:04Z', '2026-12-20T14:10:04Z'),
('66666666-6666-6666-6666-666666666602', 'payment.paid:44444444-4444-4444-4444-444444444401', 'payment.paid', 'PROCESSED', '{"orderId":"44444444-4444-4444-4444-444444444401","publicCode":"AURORA01","name":"Lia Monteiro","email":"lia.monteiro@example.com","amountCents":49700,"currency":"BRL","method":"CARD","demoScenario":"SUCCESS"}', 'AURORA01', 1, 5, NULL, NULL, '2026-12-20T15:02:09Z', '2026-12-20T15:02:12Z', '2026-12-20T15:02:12Z'),
('66666666-6666-6666-6666-666666666603', 'payment.paid:44444444-4444-4444-4444-444444444402', 'payment.paid', 'PROCESSED', '{"orderId":"44444444-4444-4444-4444-444444444402","publicCode":"AURORA02","name":"Caio Ribeiro","email":"caio.ribeiro@example.com","amountCents":49700,"currency":"BRL","method":"PIX","demoScenario":"SUCCESS"}', 'AURORA02', 1, 5, NULL, NULL, '2026-12-21T10:14:41Z', '2026-12-21T10:14:45Z', '2026-12-21T10:14:45Z'),
('66666666-6666-6666-6666-666666666604', 'payment.paid:44444444-4444-4444-4444-444444444404', 'payment.paid', 'RETRYING', '{"orderId":"44444444-4444-4444-4444-444444444404","publicCode":"AURORA04","name":"Rafael Nunes","email":"rafael.nunes@example.com","amountCents":49700,"currency":"BRL","method":"CARD","demoScenario":"SUCCESS"}', 'AURORA04', 2, 5, '2026-12-29T12:00:00Z', 'Falha temporária simulada no envio de e-mail (2/2)', '2026-12-26T13:00:13Z', '2026-12-26T13:00:20Z', NULL),
('66666666-6666-6666-6666-666666666605', 'payment.paid:44444444-4444-4444-4444-444444444405', 'payment.paid', 'DEAD', '{"orderId":"44444444-4444-4444-4444-444444444405","publicCode":"AURORA05","name":"Marina Lopes","email":"marina.lopes@example.com","amountCents":49700,"currency":"BRL","method":"PIX","demoScenario":"PERMANENT_FAILURE"}', 'AURORA05', 5, 5, NULL, 'Falha permanente simulada no CRM para payment.paid:44444444-4444-4444-4444-444444444405', '2026-12-27T08:47:03Z', '2026-12-27T08:48:10Z', '2026-12-27T08:48:10Z'),
('66666666-6666-6666-6666-666666666606', 'lead.captured:33333333-3333-3333-3333-333333333305', 'lead.captured', 'QUEUED', '{"leadId":"33333333-3333-3333-3333-333333333305","name":"Marina Lopes","email":"marina.lopes@example.com","demoScenario":"SUCCESS"}', '33333333-3333-3333-3333-333333333305', 0, 5, NULL, NULL, '2026-12-24T16:18:01Z', '2026-12-24T16:18:01Z', NULL);

INSERT INTO integration_attempts (id, event_id, attempt_number, status, error_message, started_at, finished_at) VALUES
('77777777-7777-7777-7777-777777777701', '66666666-6666-6666-6666-666666666601', 1, 'SUCCEEDED', NULL, '2026-12-20T14:10:02Z', '2026-12-20T14:10:04Z'),
('77777777-7777-7777-7777-777777777702', '66666666-6666-6666-6666-666666666602', 1, 'SUCCEEDED', NULL, '2026-12-20T15:02:10Z', '2026-12-20T15:02:12Z'),
('77777777-7777-7777-7777-777777777703', '66666666-6666-6666-6666-666666666604', 1, 'FAILED', 'Falha temporária simulada no envio de e-mail (1/2)', '2026-12-26T13:00:14Z', '2026-12-26T13:00:15Z'),
('77777777-7777-7777-7777-777777777704', '66666666-6666-6666-6666-666666666604', 2, 'FAILED', 'Falha temporária simulada no envio de e-mail (2/2)', '2026-12-26T13:00:18Z', '2026-12-26T13:00:20Z'),
('77777777-7777-7777-7777-777777777705', '66666666-6666-6666-6666-666666666605', 1, 'FAILED', 'Falha permanente simulada no CRM', '2026-12-27T08:47:04Z', '2026-12-27T08:47:05Z'),
('77777777-7777-7777-7777-777777777706', '66666666-6666-6666-6666-666666666605', 5, 'FAILED', 'Falha permanente simulada no CRM', '2026-12-27T08:48:08Z', '2026-12-27T08:48:10Z');

INSERT INTO outbox_messages (id, event_key, event_type, payload, status, attempts, created_at, published_at) VALUES
('88888888-8888-8888-8888-888888888801', 'lead.captured:33333333-3333-3333-3333-333333333301', 'lead.captured', '{"leadId":"33333333-3333-3333-3333-333333333301"}', 'PUBLISHED', 1, '2026-12-20T14:10:01Z', '2026-12-20T14:10:02Z'),
('88888888-8888-8888-8888-888888888806', 'lead.captured:33333333-3333-3333-3333-333333333305', 'lead.captured', '{"leadId":"33333333-3333-3333-3333-333333333305","name":"Marina Lopes","email":"marina.lopes@example.com","demoScenario":"SUCCESS"}', 'PENDING', 0, '2026-12-24T16:18:01Z', NULL);

INSERT INTO crm_contacts (id, email, name, stage, external_id, updated_at) VALUES
('99999999-9999-9999-9999-999999999901', 'lia.monteiro@example.com', 'Lia Monteiro', 'customer', 'crm_SEED01', '2026-12-20T15:02:12Z'),
('99999999-9999-9999-9999-999999999902', 'caio.ribeiro@example.com', 'Caio Ribeiro', 'customer', 'crm_SEED02', '2026-12-21T10:14:45Z');

INSERT INTO invoices (id, order_id, number, amount_cents, currency, body, issued_at) VALUES
('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaa1', '44444444-4444-4444-4444-444444444401', 'NF-20261220-AURORA01', 49700, 'BRL', 'Recibo de demonstração do pedido AURORA01.', '2026-12-20T15:02:12Z'),
('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaa2', '44444444-4444-4444-4444-444444444402', 'NF-20261221-AURORA02', 49700, 'BRL', 'Recibo de demonstração do pedido AURORA02.', '2026-12-21T10:14:45Z');

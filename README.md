# Checkout Integration Hub

Personal demonstration project by Gustavo Gebhardt. It is not a client delivery, and the course, brand, people, and records in the demo are fictional.

Aurora Hub sells a fictional digital course, **Integrações Confiáveis**. The public site captures leads and checks out with card or Pix. A modular backend receives signed payment webhooks, ignores duplicates, and processes CRM, receipt, and email work through SQS.

## Screenshots

Every event is a line of light. Its height is the time it took to arrive, amber means it was repeated, and a broken line is a delivery that stopped.

![Events panel, last 24 hours](docs/screenshots/dashboard.png)

![Events panel, last 7 days](docs/screenshots/dashboard-week.png)

| Sales page | Checkout |
| --- | --- |
| ![Sales page](docs/screenshots/sales-page.png) | ![Checkout](docs/screenshots/checkout.png) |

| Panel on a phone | Sales page on a phone |
| --- | --- |
| <img src="docs/screenshots/dashboard-mobile.png" alt="Events panel on a phone" width="320"> | <img src="docs/screenshots/sales-page-mobile.png" alt="Sales page on a phone" width="320"> |

## What you can try

- Sales page and lead form
- Checkout with a sandbox card or simulated Pix
- Demo scenarios: success, temporary integration failure, permanent failure
- Signed webhooks with idempotency by provider event id
- Transactional outbox, SQS, exponential backoff, dead-letter queue, and manual retry
- Events panel with every event of the last 24 hours or 7 days, the step where each one stopped, its attempts and payload, manual replay, orders, and contacts

Default payment and outbound integrations need no external account. Real adapters turn on only when the matching environment variables are set.

## Demo login

- URL: http://localhost:3000/dashboard
- Email: `operacao@aurora.demo`
- Password: `AuroraDemo!2026`

Sandbox cards:

- Approved: `4242 4242 4242 4242`, any future expiry, any 3-digit CVV
- Declined: a valid number ending in `0002`, for example `4000 0000 0000 0002`

The browser turns the test card into a sandbox token. The API receives that token only. The order stores brand and last four digits.

## Architecture

The backend is a modular monolith. Spring Modulith verifies that modules talk only through their public APIs.

```mermaid
flowchart LR
  Browser[Next.js] --> API[Spring Boot API]
  API --> PG[(PostgreSQL)]
  API --> Outbox[Transactional outbox]
  Outbox --> SQS[SQS / LocalStack]
  SQS --> Worker[Integration worker]
  Worker --> CRM[CRM adapter]
  Worker --> Mail[Email adapter]
  Worker --> Invoice[Invoice adapter]
  Provider[Sandbox or Stripe] --> Webhook[Webhook API]
  Webhook --> PG
  Webhook --> Outbox
```

```mermaid
sequenceDiagram
  participant UI as Checkout
  participant Pay as Payment provider
  participant Hook as Webhook API
  participant DB as PostgreSQL
  participant Q as SQS
  participant W as Worker

  UI->>Pay: Tokenized card or Pix
  Pay->>Hook: Signed event
  Hook->>Hook: Validate signature
  Hook->>DB: Insert receipt if event id is new
  Hook->>DB: Mark order paid and write outbox
  DB->>Q: Publish outbox message
  Q->>W: Deliver event
  W->>W: CRM, invoice, email
  W-->>Q: Retry with backoff or dead-letter
```

Modules: `identity`, `catalog`, `commerce`, `payments`, `ingestion`, `messaging`, `fulfillment`, `ops`, and open `shared`.

## Run locally

Requirements: Docker and Docker Compose.

```bash
docker compose up --build
```

- Site: http://localhost:3000
- API: http://localhost:8080
- Health: http://localhost:8080/actuator/health

Compose keeps PostgreSQL and LocalStack on the internal network. Only the site and the API ports are published. The backend talks to `postgres` and `localstack` by service name.

Flyway creates the schema and loads fictional demo leads, orders, and events. With `DEMO_SEED=true`, the API also keeps the last seven days filled with fictional traffic, including one purchase a day that stops at the CRM and can be replayed. The visual rules are in [frontend/DESIGN.md](frontend/DESIGN.md). The `demo` profile is what allows the local placeholder secrets. Without that profile the API refuses to start if `JWT_SECRET` or `WEBHOOK_SECRET` is missing or still set to the demo placeholder.

LocalStack is pinned to `localstack/localstack:4.14.0`, the last community image that starts without an account. Newer LocalStack images require `LOCALSTACK_AUTH_TOKEN`.

## Configuration

Copy `.env.example` when you want to override compose defaults. Do not commit a real `.env`.

| Variable | Default | Purpose |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `demo` in Compose | Allows local placeholder secrets and demo seed |
| `JWT_SECRET` | local demo placeholder | Signs dashboard sessions. Required and non-placeholder outside `demo` |
| `WEBHOOK_SECRET` | local demo placeholder | Sandbox webhook HMAC. Required and non-placeholder outside `demo` |
| `STRIPE_SECRET_KEY` | empty | Enables the Stripe-compatible adapter |
| `STRIPE_PUBLISHABLE_KEY` | empty | Returned to the browser for Stripe.js |
| `STRIPE_WEBHOOK_SECRET` | empty | Verifies `Stripe-Signature`. Required when `STRIPE_SECRET_KEY` is set: without it the API refuses to start |
| `DEMO_SEED` | `true` in Compose | Loads demo data and keeps the fictional traffic going |
| `CRM_MODE` | `simulated` | `http` posts contacts to `CRM_WEBHOOK_URL` |
| `EMAIL_MODE` | `simulated` | `smtp` uses the SMTP settings |
| `AWS_ENDPOINT` | LocalStack | Leave empty to use real AWS SQS |

Live use needs a Stripe account with Payment Element or Stripe.js, a webhook endpoint at `/api/webhooks/stripe`, SMTP or another mail provider, a CRM HTTP endpoint, and AWS credentials with access to the queue and dead-letter queue. Card numbers and CVV stay in the browser. This API rejects raw card data.

## Tests

```bash
cd backend && mvn test
cd frontend && npm test && npm run lint && npm run build
docker compose up -d --build
cd e2e && npm ci && npx playwright install chromium && npm test
```

Backend tests include unit checks, a Spring Modulith boundary test, and an integration test with PostgreSQL and LocalStack via Testcontainers.

## Stack notes

- Java 25, Spring Boot 4.1.4, Spring Modulith 2.1.3
- Next.js 16.5.3, React, TypeScript strict
- PostgreSQL 16 and Flyway migrations
- UI defaults to pt-BR, with an English toggle
- Dashboard timestamps use America/Sao_Paulo

## Deploy a demo

This repository is meant to be run as containers. A single VPS can run the same Compose file behind a reverse proxy with HTTPS. On AWS, run the backend and frontend images on ECS or a small VM, point `DATABASE_URL` at RDS PostgreSQL, clear `AWS_ENDPOINT` so the SDK uses real SQS, and set strong `JWT_SECRET` and `WEBHOOK_SECRET` values. Do not activate the `demo` profile on a hosted environment. Keep `DEMO_MODE=true` only while the sandbox checkout should remain available.

Do not publish the local demo passwords or placeholder secrets on a public host.

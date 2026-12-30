export type User = { email: string; displayName: string };

export type EventStatus = "QUEUED" | "PROCESSING" | "RETRYING" | "PROCESSED" | "DEAD";
export type Step = "CRM" | "INVOICE" | "EMAIL";
export type PaymentMethod = "CARD" | "PIX";

/** One event as the panel draws it. The API leaves out fields that have no value. */
export type Trace = {
  id: string;
  eventType: "payment.paid" | "lead.captured";
  status: EventStatus;
  name?: string;
  reference?: string;
  method?: PaymentMethod;
  amountCents?: number;
  failedStep?: Step;
  attemptCount: number;
  createdAt: string;
  completedAt?: string;
};

export type Timeline = { from: string; to: string; events: Trace[]; stopped: Trace[] };

export type EventDetail = {
  event: { id: string; status: EventStatus; maxAttempts: number; lastError?: string };
  payload: string;
  attempts: { attemptNumber: number; status: "STARTED" | "SUCCEEDED" | "FAILED"; errorMessage?: string; startedAt: string }[];
};

export type Page<T> = { content: T[]; totalElements: number; last: boolean };

export type Lead = { id: string; name: string; email: string; createdAt: string };

export type Order = {
  id: string;
  publicCode: string;
  customerName: string;
  customerEmail: string;
  status: string;
  paymentMethod: PaymentMethod;
  amountCents: number;
  currency: string;
  createdAt: string;
};

export type Offer = { offer: { name: string; priceCents: number; currency: string } };

export type CheckoutView = {
  publicCode: string;
  orderStatus: string;
  method: PaymentMethod;
  amountCents: number;
  currency: string;
  pixCopyPaste?: string;
};

import type { Locale } from "./i18n";

const labels: Record<Locale, Record<string, string>> = {
  "pt-BR": {
    QUEUED: "Na fila",
    PROCESSING: "Processando",
    PROCESSED: "Processado",
    RETRYING: "Em retentativa",
    DEAD: "Falha definitiva",
    STARTED: "Iniciada",
    SUCCEEDED: "Concluída",
    FAILED: "Falhou",
    PAID: "Pago",
    PENDING: "Pendente",
    CARD: "Cartão",
    PIX: "Pix",
    "lead.captured": "Lead capturado",
    "payment.paid": "Pagamento confirmado",
  },
  en: {
    QUEUED: "Queued",
    PROCESSING: "Processing",
    PROCESSED: "Processed",
    RETRYING: "Retrying",
    DEAD: "Dead letter",
    STARTED: "Started",
    SUCCEEDED: "Succeeded",
    FAILED: "Failed",
    PAID: "Paid",
    PENDING: "Pending",
    CARD: "Card",
    PIX: "Pix",
    "lead.captured": "Lead captured",
    "payment.paid": "Payment confirmed",
  },
};

export function labelFor(value: string, locale: Locale): string {
  return labels[locale][value] ?? value;
}

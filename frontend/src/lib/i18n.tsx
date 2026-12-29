"use client";

import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";

export type Locale = "pt-BR" | "en";

const dict = {
  "pt-BR": {
    brand: "Aurora Hub",
    demoNote: "Projeto pessoal de demonstração",
    navCourse: "O curso",
    navCheckout: "Checkout",
    navPanel: "Painel",
    lang: "EN",
    heroKicker: "Curso digital fictício",
    heroTitle: "Integrações Confiáveis",
    heroLead: "Um programa sobre checkout, webhooks assinados, idempotência e fila. A página vende o curso; o sistema por trás mostra o caminho do pagamento até o evento processado.",
    buy: "Ir para o checkout",
    priceLabel: "Investimento único",
    curriculumTitle: "O que o programa cobre",
    curriculumLead: "Conteúdo de estudo, sem promessa de resultado comercial.",
    m1t: "Checkout e meios de pagamento",
    m1d: "Cartão tokenizado e Pix, com o número completo fora do pedido.",
    m2t: "Webhooks com assinatura",
    m2d: "Validação HMAC, janela de tempo e resposta estável para o provedor.",
    m3t: "Idempotência",
    m3d: "O mesmo evento pode chegar duas vezes e o pedido muda uma vez só.",
    m4t: "Fila, retentativa e fila de mortos",
    m4d: "Outbox transacional, backoff exponencial e reenvio manual.",
    leadTitle: "Receba o programa por e-mail",
    leadLead: "Lista de demonstração. Os dados ficam neste ambiente local.",
    name: "Nome",
    email: "E-mail",
    phone: "Telefone (opcional)",
    consent: "Autorizo o contato sobre este curso de demonstração.",
    sendLead: "Quero receber",
    leadOk: "Contato registrado. O evento entra na fila de integração.",
    faqTitle: "Perguntas frequentes",
    faq1q: "Este pagamento é real?",
    faq1a: "Não. O modo padrão usa um provedor sandbox. Cartões de teste não cobram ninguém.",
    faq2q: "Onde vejo os eventos?",
    faq2a: "No painel autenticado, com linha do tempo, tentativas e reenvio.",
    checkoutTitle: "Checkout",
    checkoutLead: "Cartão de teste: 4242 4242 4242 4242. Recusa: final 0002.",
    methodCard: "Cartão",
    methodPix: "Pix",
    cardNumber: "Número do cartão",
    expiry: "Validade",
    cvv: "CVV",
    holder: "Nome no cartão",
    document: "CPF (opcional)",
    scenario: "Cenário da demonstração",
    scenarioOk: "Sucesso",
    scenarioTemp: "Falha temporária (retentativas)",
    scenarioDead: "Falha permanente (fila de mortos)",
    pay: "Pagar",
    pixWait: "Pix gerado. Confirme o pagamento simulado para disparar o webhook.",
    confirmPix: "Simular pagamento do Pix",
    copyPix: "Pix copia e cola",
    paidTitle: "Pagamento confirmado",
    paidLead: "O webhook foi aceito e as integrações seguem pela fila.",
    order: "Pedido",
    loading: "Carregando…",
    empty: "Nada por aqui ainda.",
    error: "Não foi possível carregar.",
    loginTitle: "Entrar no painel",
    loginLead: "Acesso da operação. A sessão usa cookie HttpOnly.",
    password: "Senha",
    enter: "Entrar",
    logout: "Sair",
    kpis: "Indicadores dos eventos gravados",
    leads: "Leads",
    paidOrders: "Pedidos pagos",
    events: "Eventos",
    processed: "Processados",
    retrying: "Em retentativa",
    dead: "Fila de mortos",
    timeline: "Linha do tempo",
    status: "Status",
    type: "Tipo",
    all: "Todos",
    retry: "Reenviar",
    attempts: "Tentativas",
    payload: "Payload",
    orders: "Pedidos",
    filter: "Filtrar",
    footerNote: "Aurora Hub e o curso são fictícios.",
    when: "Quando",
    amount: "Valor",
    backHome: "Voltar à página do curso",
  },
  en: {
    brand: "Aurora Hub",
    demoNote: "Personal demonstration project",
    navCourse: "The course",
    navCheckout: "Checkout",
    navPanel: "Dashboard",
    lang: "PT",
    heroKicker: "Fictional digital course",
    heroTitle: "Reliable Integrations",
    heroLead: "A program about checkout, signed webhooks, idempotency, and queues. The page sells the course; the system behind it shows the path from payment to a processed event.",
    buy: "Go to checkout",
    priceLabel: "One-time price",
    curriculumTitle: "What the program covers",
    curriculumLead: "Study material, with no commercial outcome promised.",
    m1t: "Checkout and payment methods",
    m1d: "Tokenized card and Pix, with the full card number kept out of the order.",
    m2t: "Signed webhooks",
    m2d: "HMAC validation, time window, and a stable response to the provider.",
    m3t: "Idempotency",
    m3d: "The same event can arrive twice and the order changes only once.",
    m4t: "Queue, retry, and dead-letter",
    m4d: "Transactional outbox, exponential backoff, and manual replay.",
    leadTitle: "Get the syllabus by email",
    leadLead: "Demonstration list. Data stays in this local environment.",
    name: "Name",
    email: "Email",
    phone: "Phone (optional)",
    consent: "I agree to be contacted about this demonstration course.",
    sendLead: "Send me the syllabus",
    leadOk: "Contact saved. The event enters the integration queue.",
    faqTitle: "FAQ",
    faq1q: "Is this a real charge?",
    faq1a: "No. The default mode uses a sandbox provider. Test cards charge no one.",
    faq2q: "Where do I see events?",
    faq2a: "In the authenticated dashboard, with timeline, attempts, and replay.",
    checkoutTitle: "Checkout",
    checkoutLead: "Test card: 4242 4242 4242 4242. Decline: ending 0002.",
    methodCard: "Card",
    methodPix: "Pix",
    cardNumber: "Card number",
    expiry: "Expiry",
    cvv: "CVV",
    holder: "Name on card",
    document: "Tax id (optional)",
    scenario: "Demo scenario",
    scenarioOk: "Success",
    scenarioTemp: "Temporary failure (retries)",
    scenarioDead: "Permanent failure (dead-letter)",
    pay: "Pay",
    pixWait: "Pix created. Confirm the simulated payment to fire the webhook.",
    confirmPix: "Simulate Pix payment",
    copyPix: "Pix copy-and-paste",
    paidTitle: "Payment confirmed",
    paidLead: "The webhook was accepted and integrations continue through the queue.",
    order: "Order",
    loading: "Loading…",
    empty: "Nothing here yet.",
    error: "Could not load.",
    loginTitle: "Sign in to the dashboard",
    loginLead: "Operations access. The session uses an HttpOnly cookie.",
    password: "Password",
    enter: "Sign in",
    logout: "Sign out",
    kpis: "Indicators from stored events",
    leads: "Leads",
    paidOrders: "Paid orders",
    events: "Events",
    processed: "Processed",
    retrying: "Retrying",
    dead: "Dead-letter",
    timeline: "Timeline",
    status: "Status",
    type: "Type",
    all: "All",
    retry: "Replay",
    attempts: "Attempts",
    payload: "Payload",
    orders: "Orders",
    filter: "Filter",
    footerNote: "Aurora Hub and the course are fictional.",
    when: "When",
    amount: "Amount",
    backHome: "Back to the course page",
  },
} as const;

type Key = keyof typeof dict["pt-BR"];

const LocaleContext = createContext<{ locale: Locale; t: (key: Key) => string; toggle: () => void } | null>(null);

export function LocaleProvider({ children }: { children: ReactNode }) {
  const [locale, setLocale] = useState<Locale>("pt-BR");

  useEffect(() => {
    const saved = window.localStorage.getItem("hub-locale");
    if (saved === "en" || saved === "pt-BR") {
      setLocale(saved);
      document.documentElement.lang = saved;
    }
  }, []);

  const value = useMemo(
    () => ({
      locale,
      t: (key: Key) => dict[locale][key],
      toggle: () => {
        const next = locale === "pt-BR" ? "en" : "pt-BR";
        window.localStorage.setItem("hub-locale", next);
        document.documentElement.lang = next;
        setLocale(next);
      },
    }),
    [locale],
  );

  return <LocaleContext.Provider value={value}>{children}</LocaleContext.Provider>;
}

export function useI18n() {
  const ctx = useContext(LocaleContext);
  if (!ctx) throw new Error("LocaleProvider missing");
  return ctx;
}

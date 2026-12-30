"use client";

import Link from "next/link";
import { useEffect, useRef, useState, type ComponentProps, type FormEvent } from "react";
import { Curtain } from "@/components/Curtain";
import { PublicFrame } from "@/components/Frame";
import { api, errorText } from "@/lib/api";
import { formatMoney } from "@/lib/format";
import { useI18n } from "@/lib/i18n";
import type { Light } from "@/lib/light";
import { CardError, createSandboxToken, type CardField } from "@/lib/sandboxToken";
import type { CheckoutView, PaymentMethod } from "@/lib/types";
import { useOffer } from "@/lib/useOffer";

const TEST_CARD = { number: "4242 4242 4242 4242", expiry: "12/30", cvv: "123" };
const PREVIEWS: Record<string, Light[]> = {
  SUCCESS: [{ id: "preview", at: 0, reach: 1, tone: "delivered" }],
  TRANSIENT_FAILURE: [{ id: "preview", at: 0, reach: 1, tone: "repeated" }],
  PERMANENT_FAILURE: [{ id: "preview", at: 0, reach: 1, tone: "stopped" }],
};

export function Checkout() {
  const { t, locale } = useI18n();
  const { offer, error: offerError } = useOffer();
  const [order, setOrder] = useState<CheckoutView | null>(null);
  const [scenario, setScenario] = useState("SUCCESS");
  const waiting = order?.orderStatus === "PENDING";
  const code = order?.publicCode;

  // The order only changes when the signed webhook arrives, so the page asks until it does.
  useEffect(() => {
    if (!waiting || !code) return;
    const timer = window.setInterval(() => {
      api<CheckoutView>(`/api/checkout/${code}`).then(setOrder).catch(() => undefined);
    }, 1200);
    return () => window.clearInterval(timer);
  }, [waiting, code]);

  if (order?.orderStatus === "PAID") {
    return <PublicFrame><Paid order={order} /></PublicFrame>;
  }

  const price = offer && formatMoney(offer.priceCents, locale, offer.currency);
  return (
    <PublicFrame>
      <div className="gutter split even" style={{ paddingBlock: "2.125rem 5rem" }}>
        <div className="stay">
          <h1 className="title">{t.heroCourse}</h1>
          <p className="price">{price ?? "…"}</p>
          <p className="lead" style={{ marginTop: "1rem" }}>{t.checkoutAccess}</p>
          {offerError && <p className="coral" role="alert">{offerError}</p>}
          <div className="preview" aria-hidden>
            <Curtain lights={PREVIEWS[scenario]} height={300} thickness={5} />
            {t.scenarios.filter(([value]) => value === scenario).map(([value, title, help]) => <p key={value}>{title}<span>{help}</span></p>)}
          </div>
        </div>
        {order?.method === "PIX" && waiting
          ? <Pix order={order} onChange={setOrder} />
          : <Payment price={price} order={order} scenario={scenario} onScenario={setScenario} onCreated={setOrder} />}
      </div>
    </PublicFrame>
  );
}

type PaymentProps = {
  price: string | null;
  order: CheckoutView | null;
  scenario: string;
  onScenario: (scenario: string) => void;
  onCreated: (order: CheckoutView) => void;
};

function Payment({ price, order, scenario, onScenario, onCreated }: PaymentProps) {
  const { t } = useI18n();
  const [method, setMethod] = useState<PaymentMethod>("CARD");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [wrong, setWrong] = useState<CardField | null>(null);
  const form = useRef<HTMLFormElement>(null);
  const busy = sending || order?.orderStatus === "PENDING";

  function fillTestCard() {
    const fields = form.current?.elements;
    if (!fields) return;
    for (const [name, value] of Object.entries(TEST_CARD)) (fields.namedItem(name) as HTMLInputElement).value = value;
    const holder = fields.namedItem("holder") as HTMLInputElement;
    holder.value ||= (fields.namedItem("name") as HTMLInputElement).value || "Helena Prado";
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "");
    setSending(true);
    setError(null);
    setWrong(null);
    try {
      const paymentToken = method === "CARD"
        ? createSandboxToken({ holder: text("holder"), number: text("number"), expiry: text("expiry"), cvv: text("cvv") }).token
        : undefined;
      onCreated(await api<CheckoutView>("/api/checkout", {
        method: "POST",
        body: JSON.stringify({
          name: text("name"),
          email: text("email"),
          document: text("document"),
          method,
          paymentToken,
          demoScenario: scenario,
        }),
      }));
    } catch (failure) {
      if (failure instanceof CardError) {
        setWrong(failure.field);
        (form.current?.elements.namedItem(failure.field) as HTMLInputElement).focus();
      } else {
        setError(errorText(failure));
      }
    } finally {
      setSending(false);
    }
  }

  return (
    <form ref={form} className="stack" onSubmit={submit}>
      <div className="words" role="group" aria-label={t.payWith}>
        {(["CARD", "PIX"] as const).map((option) => (
          <button key={option} type="button" className="heading" aria-pressed={method === option} onClick={() => setMethod(option)}>
            {option === "CARD" ? t.card : t.pix}
          </button>
        ))}
      </div>
      <label className="field"><span>{t.name}</span><input className="input" name="name" autoComplete="name" required maxLength={120} /></label>
      <label className="field"><span>{t.email}</span><input className="input" name="email" type="email" autoComplete="email" required maxLength={180} /></label>
      <label className="field"><span>{t.document}</span><input className="input" name="document" inputMode="numeric" maxLength={20} /></label>
      {/* Kept in place while paying with Pix, so changing one's mind does not erase the card. */}
      <fieldset className="stack" hidden={method !== "CARD"} disabled={method !== "CARD"} aria-label={t.card} onInput={() => setWrong(null)}>
        <CardInput name="number" label={t.cardNumber} wrong={wrong} inputMode="numeric" placeholder={TEST_CARD.number} />
        <CardInput name="holder" label={t.holder} wrong={wrong} />
        <div className="pair">
          <CardInput name="expiry" label={t.expiry} wrong={wrong} placeholder={TEST_CARD.expiry} />
          <CardInput name="cvv" label={t.cvv} wrong={wrong} inputMode="numeric" placeholder={TEST_CARD.cvv} />
        </div>
        <p className="soft"><button type="button" className="link" onClick={fillTestCard}>{t.testCard}</button>. {t.testCardHelp}</p>
      </fieldset>
      <fieldset style={{ marginTop: "0.5rem" }}>
        <legend className="heading" style={{ marginBottom: "0.75rem" }}>{t.scenario}</legend>
        {t.scenarios.map(([value, title, help]) => (
          <label key={value} className="outcome">
            <input type="radio" name="scenario" value={value} checked={scenario === value} onChange={() => onScenario(value)} />
            <span>{title}</span>
            <span>{help}</span>
          </label>
        ))}
      </fieldset>
      {error && <p className="coral" role="alert">{error}</p>}
      {order?.orderStatus === "FAILED" && !error && <p className="coral" role="alert">{t.declined}</p>}
      <button className="btn" disabled={busy || !price} type="submit">{busy ? t.paying : t.pay(price ?? "")}</button>
    </form>
  );
}

function CardInput({ name, label, wrong, ...input }: { name: CardField; label: string; wrong: CardField | null } & ComponentProps<"input">) {
  const { t } = useI18n();
  const invalid = wrong === name;
  return (
    <div>
      <label className="field"><span>{label}</span><input {...input} className="input" name={name} autoComplete="off" required aria-invalid={invalid} aria-describedby={invalid ? `${name}-error` : undefined} /></label>
      {invalid && <p id={`${name}-error`} className="coral">{t.cardErrors[name]}</p>}
    </div>
  );
}

function Pix({ order, onChange }: { order: CheckoutView; onChange: (order: CheckoutView) => void }) {
  const { t } = useI18n();
  const [confirming, setConfirming] = useState(false);
  const [copied, setCopied] = useState(false);
  const code = useRef<HTMLTextAreaElement>(null);
  const [error, setError] = useState<string | null>(null);

  async function confirm() {
    setConfirming(true);
    setError(null);
    try {
      onChange(await api<CheckoutView>(`/api/sandbox/pix/${order.publicCode}/confirm`, { method: "POST" }));
    } catch (failure) {
      setError(errorText(failure));
      setConfirming(false);
    }
  }

  function copy() {
    // Without permission for the clipboard, the code is left selected to be copied by hand.
    code.current?.select();
    navigator.clipboard?.writeText(order.pixCopyPaste ?? "").then(() => setCopied(true), () => undefined);
  }

  return (
    <section className="stack">
      <h2 className="title">{t.pixReady}</h2>
      <p className="soft">{t.pixHelp}</p>
      <label className="field"><span>{t.pixCopy}</span><textarea ref={code} className="input" readOnly rows={4} value={order.pixCopyPaste ?? ""} /></label>
      <div><button className="btn quiet" type="button" onClick={copy}><span aria-live="polite">{copied ? t.copiedPix : t.copyPix}</span></button></div>
      {error && <p className="coral" role="alert">{error}</p>}
      <button className="btn" type="button" disabled={confirming} onClick={confirm}>{confirming ? t.waitingPayment : t.confirmPix}</button>
    </section>
  );
}

/** The payment has just become a line of light, the same one the panel shows. */
function Paid({ order }: { order: CheckoutView }) {
  const { t, locale } = useI18n();
  return (
    <section className="gutter hero">
      <h1 className="display">{t.paid}</h1>
      <div className="hero-light"><Curtain lights={PREVIEWS.SUCCESS} height={360} phoneHeight={240} thickness={5} />
        <p className="beside">{order.publicCode}<span>{formatMoney(order.amountCents, locale, order.currency)}</span></p>
      </div>
      <div className="offer" style={{ marginBottom: "4rem" }}>
        <p className="lead">{t.paidLead(order.publicCode)}</p>
        <div className="offer-buy">
          <Link className="link" href="/">{t.backToCourse}</Link>
          <Link className="btn" href={`/dashboard?pedido=${order.publicCode}`}>{t.watchIt}</Link>
        </div>
      </div>
    </section>
  );
}

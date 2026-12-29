"use client";

import { FormEvent, useEffect, useState } from "react";
import { SiteHeader } from "@/components/SiteHeader";
import { api, RequestError } from "@/lib/api";
import { useI18n } from "@/lib/i18n";
import { formatMoney } from "@/lib/money";
import { createSandboxToken } from "@/lib/sandboxToken";

type OfferResponse = {
  offer: { priceCents: number; currency: string; name: string };
  demoMode: boolean;
  paymentMode: string;
};

type CheckoutView = {
  publicCode: string;
  orderStatus: string;
  method: string;
  amountCents: number;
  currency: string;
  paymentStatus: string;
  pixCopyPaste?: string;
  cardLast4?: string;
};

export default function CheckoutPage() {
  const { t, locale } = useI18n();
  const [offer, setOffer] = useState<OfferResponse | null>(null);
  const [method, setMethod] = useState<"CARD" | "PIX">("CARD");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [checkout, setCheckout] = useState<CheckoutView | null>(null);

  useEffect(() => {
    api<OfferResponse>("/api/catalog/offer").then(setOffer).catch(() => setError(t("error")));
  }, [t]);

  useEffect(() => {
    if (!checkout || checkout.orderStatus === "PAID" || checkout.orderStatus === "FAILED") return;
    const timer = window.setInterval(() => {
      api<CheckoutView>(`/api/checkout/${checkout.publicCode}`).then(setCheckout).catch(() => undefined);
    }, 1200);
    return () => window.clearInterval(timer);
  }, [checkout]);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    setError("");
    try {
      let paymentToken: string | undefined;
      if (method === "CARD") {
        paymentToken = createSandboxToken({
          holder: String(form.get("holder") ?? ""),
          number: String(form.get("number") ?? ""),
          expiry: String(form.get("expiry") ?? ""),
          cvv: String(form.get("cvv") ?? ""),
        }).token;
      }
      const created = await api<CheckoutView>("/api/checkout", {
        method: "POST",
        body: JSON.stringify({
          name: form.get("name"),
          email: form.get("email"),
          document: form.get("document"),
          method,
          paymentToken,
          demoScenario: form.get("scenario"),
        }),
      });
      setCheckout(created);
    } catch (err) {
      setError(err instanceof RequestError || err instanceof Error ? err.message : t("error"));
    } finally {
      setBusy(false);
    }
  }

  async function confirmPix() {
    if (!checkout) return;
    setBusy(true);
    try {
      await api(`/api/sandbox/pix/${checkout.publicCode}/confirm`, { method: "POST" });
      const latest = await api<CheckoutView>(`/api/checkout/${checkout.publicCode}`);
      setCheckout(latest);
    } catch (err) {
      setError(err instanceof RequestError ? err.message : t("error"));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <SiteHeader />
      <main className="shell section grid-2">
        <aside className="panel summary">
          <div className="kicker">{t("checkoutTitle")}</div>
          <h1>{t("summaryTitle")}</h1>
          <p className="lead">{t("checkoutLead")}</p>
          <dl>
            <div><dt>{t("summaryItem")}</dt><dd>{offer ? formatMoney(offer.offer.priceCents, offer.offer.currency, locale) : t("loading")}</dd></div>
            <div><dt>{t("summaryAccess")}</dt><dd>{t("summaryPay")}</dd></div>
          </dl>
        </aside>

        {checkout?.orderStatus === "PAID" ? (
          <section className="panel" style={{ padding: 22 }}>
            <h2>{t("paidTitle")}</h2>
            <p className="lead">{t("paidLead")}</p>
            <p>{t("order")}: <strong>{checkout.publicCode}</strong></p>
            <p><a href="/">{t("backHome")}</a></p>
          </section>
        ) : checkout?.method === "PIX" ? (
          <section className="panel" style={{ padding: 22, display: "grid", gap: 12 }}>
            <h2>{t("methodPix")}</h2>
            <p>{t("pixWait")}</p>
            <label>{t("copyPix")}<textarea readOnly value={checkout.pixCopyPaste ?? ""} rows={4} /></label>
            <button className="primary" type="button" onClick={confirmPix} disabled={busy}>{t("confirmPix")}</button>
            {error ? <p className="bad">{error}</p> : null}
          </section>
        ) : (
          <form className="card" onSubmit={onSubmit}>
            <div className="row">
              <button type="button" className={`choice ${method === "CARD" ? "active" : ""}`} onClick={() => setMethod("CARD")}>{t("methodCard")}</button>
              <button type="button" className={`choice ${method === "PIX" ? "active" : ""}`} onClick={() => setMethod("PIX")}>{t("methodPix")}</button>
            </div>
            <label>{t("name")}<input name="name" required /></label>
            <label>{t("email")}<input name="email" type="email" required /></label>
            <label>{t("document")}<input name="document" /></label>
            {method === "CARD" ? (
              <>
                <label>{t("holder")}<input name="holder" required /></label>
                <label>{t("cardNumber")}<input name="number" inputMode="numeric" required placeholder="4242 4242 4242 4242" /></label>
                <div className="row">
                  <label style={{ flex: 1 }}>{t("expiry")}<input name="expiry" required placeholder="12/30" /></label>
                  <label style={{ flex: 1 }}>{t("cvv")}<input name="cvv" required placeholder="123" /></label>
                </div>
              </>
            ) : null}
            <label>{t("scenario")}
              <select name="scenario" defaultValue="SUCCESS">
                <option value="SUCCESS">{t("scenarioOk")}</option>
                <option value="TRANSIENT_FAILURE">{t("scenarioTemp")}</option>
                <option value="PERMANENT_FAILURE">{t("scenarioDead")}</option>
              </select>
            </label>
            <button className="primary" disabled={busy} type="submit">{busy ? t("loading") : t("pay")}</button>
            {error ? <p className="bad">{error}</p> : null}
            {checkout?.orderStatus === "FAILED" ? <p className="bad">{t("declined")}</p> : null}
          </form>
        )}
      </main>
    </>
  );
}

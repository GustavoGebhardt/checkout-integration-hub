"use client";

import Link from "next/link";
import { FormEvent, useEffect, useState } from "react";
import { SiteHeader } from "@/components/SiteHeader";
import { api, RequestError } from "@/lib/api";
import { useI18n } from "@/lib/i18n";
import { formatMoney } from "@/lib/money";

type OfferResponse = {
  offer: { name: string; headline: string; description: string; priceCents: number; currency: string };
  demoMode: boolean;
};

export default function HomePage() {
  const { t, locale } = useI18n();
  const [offer, setOffer] = useState<OfferResponse | null>(null);
  const [loadError, setLoadError] = useState(false);
  const [leadState, setLeadState] = useState<"idle" | "saving" | "ok" | "error">("idle");
  const [leadMessage, setLeadMessage] = useState("");

  useEffect(() => {
    api<OfferResponse>("/api/catalog/offer")
      .then(setOffer)
      .catch(() => setLoadError(true));
  }, []);

  async function onLead(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setLeadState("saving");
    const formElement = event.currentTarget;
    try {
      await api("/api/leads", {
        method: "POST",
        body: JSON.stringify({
          name: form.get("name"),
          email: form.get("email"),
          phone: form.get("phone"),
          consent: form.get("consent") === "on",
        }),
      });
      setLeadState("ok");
      setLeadMessage(t("leadOk"));
      formElement.reset();
    } catch (error) {
      setLeadState("error");
      setLeadMessage(error instanceof RequestError ? error.message : t("error"));
    }
  }

  return (
    <>
      <SiteHeader />
      <main className="shell">
        <section className="hero">
          <div className="hero-copy">
            <div className="kicker">{t("heroKicker")}</div>
            <h1>{t("heroTitle")}</h1>
            <p className="lead">{t("heroLead")}</p>
            <div className="row" style={{ marginTop: 22 }}>
              <Link className="primary" href="/checkout">{t("buy")}</Link>
            </div>
          </div>
          <aside className="price-card">
            <div>
              <div className="kicker">{t("priceLabel")}</div>
              {loadError ? <p className="bad">{t("error")}</p> : null}
              {!offer && !loadError ? <p>{t("loading")}</p> : null}
              {offer ? <div className="price">{formatMoney(offer.offer.priceCents, offer.offer.currency, locale)}</div> : null}
              <p className="lead">{t("priceLead")}</p>
            </div>
            <Link className="primary" href="/checkout">{t("buy")}</Link>
          </aside>
        </section>

        <section className="section">
          <h2>{t("benefitsTitle")}</h2>
          <p className="lead">{t("benefitsLead")}</p>
          <div className="grid-3" style={{ marginTop: 18 }}>
            <article className="module"><h3>{t("b1t")}</h3><p>{t("b1d")}</p></article>
            <article className="module"><h3>{t("b2t")}</h3><p>{t("b2d")}</p></article>
            <article className="module"><h3>{t("b3t")}</h3><p>{t("b3d")}</p></article>
          </div>
        </section>

        <section className="section" id="programa">
          <h2>{t("curriculumTitle")}</h2>
          <p className="lead">{t("curriculumLead")}</p>
          <div className="grid-4" style={{ marginTop: 18 }}>
            <article className="module"><h3>{t("m1t")}</h3><p>{t("m1d")}</p></article>
            <article className="module"><h3>{t("m2t")}</h3><p>{t("m2d")}</p></article>
            <article className="module"><h3>{t("m3t")}</h3><p>{t("m3d")}</p></article>
            <article className="module"><h3>{t("m4t")}</h3><p>{t("m4d")}</p></article>
          </div>
        </section>

        <section className="section grid-2">
          <div>
            <h2>{t("leadTitle")}</h2>
            <p className="lead">{t("leadLead")}</p>
          </div>
          <form className="card" onSubmit={onLead}>
            <label>{t("name")}<input name="name" required maxLength={120} /></label>
            <label>{t("email")}<input name="email" type="email" required /></label>
            <label>{t("phone")}<input name="phone" maxLength={40} /></label>
            <label style={{ display: "flex", gap: 8, alignItems: "center" }}>
              <input name="consent" type="checkbox" required /> {t("consent")}
            </label>
            <button className="primary" disabled={leadState === "saving"} type="submit">{t("sendLead")}</button>
            {leadMessage ? <p className={leadState === "ok" ? "ok" : "bad"}>{leadMessage}</p> : null}
          </form>
        </section>

        <section className="section">
          <h2>{t("faqTitle")}</h2>
          <div className="grid-2" style={{ marginTop: 16 }}>
            <article className="faq"><h3>{t("faq1q")}</h3><p>{t("faq1a")}</p></article>
            <article className="faq"><h3>{t("faq2q")}</h3><p>{t("faq2a")}</p></article>
            <article className="faq"><h3>{t("faq3q")}</h3><p>{t("faq3a")}</p></article>
            <article className="faq"><h3>{t("faq4q")}</h3><p>{t("faq4a")}</p></article>
          </div>
        </section>

        <section className="section closing">
          <div>
            <h2>{t("closingTitle")}</h2>
            <p className="lead">{t("closingLead")}</p>
          </div>
          <Link className="primary" href="/checkout">{t("buy")}</Link>
        </section>
      </main>
      <footer className="shell footer">{t("brand")}</footer>
    </>
  );
}

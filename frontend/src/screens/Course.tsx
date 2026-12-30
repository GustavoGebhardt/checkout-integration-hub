"use client";

import Link from "next/link";
import { useMemo, useRef, useState, type FormEvent } from "react";
import { Curtain } from "@/components/Curtain";
import { PublicFrame } from "@/components/Frame";
import { api } from "@/lib/api";
import { formatMoney } from "@/lib/format";
import { useI18n } from "@/lib/i18n";
import { sampleDay, STOPPED_AT, type Light } from "@/lib/light";
import { useAction } from "@/lib/useLive";
import { useOffer } from "@/lib/useOffer";

export function Course() {
  const { t } = useI18n();
  return (
    <PublicFrame>
      <Hero />
      <section className="section gutter">
        <h2 className="title">{t.modulesTitle}</h2>
        <ul className="rows" style={{ marginTop: "2.25rem" }}>
          {t.modules.map(([title, text]) => (
            <li key={title} className="module">
              <h3 className="heading">{title}</h3>
              <p className="soft">{text}</p>
            </li>
          ))}
        </ul>
      </section>
      <LeadForm />
      <section className="section gutter split">
        <h2 className="title">{t.faqTitle}</h2>
        <div className="rows">
          {t.faq.map(([question, answer]) => (
            <details key={question} className="faq">
              <summary>{question}</summary>
              <p>{answer}</p>
            </details>
          ))}
        </div>
      </section>
    </PublicFrame>
  );
}

/** One payment of the day is broken, and the visitor can do what the course teaches: replay it. */
function Hero() {
  const { t, locale } = useI18n();
  const { offer, error } = useOffer();
  const [healed, setHealed] = useState(false);
  const headline = useRef<HTMLHeadingElement>(null);
  const lights = useMemo<Light[]>(
    () => [...sampleDay, { id: "broken", at: STOPPED_AT, reach: healed ? 0.8 : 1, tone: healed ? "repeated" : "stopped" }],
    [healed],
  );

  return (
    <section className="hero gutter">
      <h1 ref={headline} tabIndex={-1} className="display">{healed ? t.heroHealed : t.heroBroken}</h1>
      <div className="hero-light">
        <Curtain lights={lights} height={360} phoneHeight={240} />
        {!healed && (
          <div className="hero-replay" style={{ left: `${STOPPED_AT * 100}%` }}>
            <p className="coral">{t.heroStopped}</p>
            <button type="button" className="btn" onClick={() => { setHealed(true); headline.current?.focus({ preventScroll: true }); }}>{t.heroReplay}</button>
          </div>
        )}
      </div>
      <div className="offer">
        <p className="lead"><strong>{t.heroCourse}</strong> {t.heroLead}</p>
        <div className="offer-buy">
          <p className={error ? "coral" : "soft"}>{offer ? t.price(formatMoney(offer.priceCents, locale, offer.currency)) : (error ?? t.loading)}</p>
          <Link className="btn" href="/checkout">{t.enroll}</Link>
        </div>
      </div>
    </section>
  );
}

function LeadForm() {
  const { t } = useI18n();
  const { run, pending, error } = useAction();
  const [saved, setSaved] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const element = event.currentTarget;
    const form = new FormData(element);
    setSaved(false);
    const done = await run(() =>
      api("/api/leads", {
        method: "POST",
        body: JSON.stringify({
          name: form.get("name"),
          email: form.get("email"),
          phone: form.get("phone"),
          consent: form.get("consent") === "on",
        }),
      }),
    );
    if (done) element.reset();
    setSaved(done);
  }

  return (
    <section className="gutter split even">
      <div>
        <h2 className="title">{t.leadTitle}</h2>
        <p className="lead" style={{ marginTop: "0.75rem" }}>{t.leadLead}</p>
      </div>
      <form className="stack" onSubmit={submit}>
        <label className="field"><span>{t.name}</span><input className="input" name="name" autoComplete="name" required maxLength={120} /></label>
        <label className="field"><span>{t.email}</span><input className="input" name="email" type="email" autoComplete="email" required maxLength={180} /></label>
        <label className="field"><span>{t.phone}</span><input className="input" name="phone" type="tel" autoComplete="tel" maxLength={40} /></label>
        <label className="check"><input name="consent" type="checkbox" required /> {t.consent}</label>
        <div><button className="btn" disabled={pending} type="submit">{t.sendLead}</button></div>
        {error && <p className="coral" role="alert">{error}</p>}
        {saved && <p role="status">{t.leadSaved}</p>}
      </form>
    </section>
  );
}

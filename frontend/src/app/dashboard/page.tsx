"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import { SiteHeader } from "@/components/SiteHeader";
import { api, RequestError } from "@/lib/api";
import { useI18n } from "@/lib/i18n";
import { labelFor } from "@/lib/labels";
import { formatMoney, formatWhen } from "@/lib/money";

type User = { email: string; displayName: string };
type Kpis = { leads: number; paidOrders: number; events: number; processed: number; retrying: number; dead: number; queued: number };
type EventSummary = {
  id: string; eventKey: string; eventType: string; status: string; correlationId?: string; reference?: string;
  attemptCount: number; maxAttempts: number; lastError?: string; createdAt: string;
};
type EventDetail = {
  event: EventSummary;
  payload: string;
  attempts: { attemptNumber: number; status: string; errorMessage?: string; startedAt: string }[];
};
type Page<T> = { content: T[] };
type Lead = { id: string; name: string; email: string; createdAt: string };
type Order = { id: string; publicCode: string; customerName: string; status: string; paymentMethod: string; amountCents: number; createdAt: string };
type DayBucket = { day: string; processed: number; retrying: number; dead: number; queued: number; total: number };

export default function DashboardPage() {
  const { t, locale } = useI18n();
  const [user, setUser] = useState<User | null>(null);
  const [booting, setBooting] = useState(true);
  const [loginError, setLoginError] = useState("");
  const [kpis, setKpis] = useState<Kpis | null>(null);
  const [series, setSeries] = useState<DayBucket[]>([]);
  const [events, setEvents] = useState<EventSummary[]>([]);
  const [leads, setLeads] = useState<Lead[]>([]);
  const [orders, setOrders] = useState<Order[]>([]);
  const [status, setStatus] = useState("");
  const [type, setType] = useState("");
  const [detail, setDetail] = useState<EventDetail | null>(null);
  const [loadError, setLoadError] = useState("");
  const [tab, setTab] = useState<"events" | "leads" | "orders">("events");

  const load = useCallback(async () => {
    setLoadError("");
    try {
      const params = new URLSearchParams();
      if (status) params.set("status", status);
      if (type) params.set("type", type);
      params.set("size", "50");
      const [kpiData, seriesData, eventPage, leadPage, orderPage] = await Promise.all([
        api<Kpis>("/api/dashboard/kpis"),
        api<DayBucket[]>("/api/dashboard/series"),
        api<Page<EventSummary>>(`/api/dashboard/events?${params}`),
        api<Page<Lead>>("/api/dashboard/leads?size=50"),
        api<Page<Order>>("/api/dashboard/orders?size=50"),
      ]);
      setKpis(kpiData);
      setSeries(seriesData);
      setEvents(eventPage.content);
      setLeads(leadPage.content);
      setOrders(orderPage.content);
    } catch (error) {
      setLoadError(error instanceof RequestError ? error.message : t("error"));
    }
  }, [status, type, t]);

  useEffect(() => {
    api<User>("/api/auth/me")
      .then((me) => setUser(me))
      .catch(() => setUser(null))
      .finally(() => setBooting(false));
  }, []);

  useEffect(() => {
    if (user) void load();
  }, [user, load]);

  async function login(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setLoginError("");
    try {
      const session = await api<{ user: User }>("/api/auth/login", {
        method: "POST",
        body: JSON.stringify({ email: form.get("email"), password: form.get("password") }),
      });
      setUser(session.user);
    } catch (error) {
      setLoginError(error instanceof RequestError ? error.message : t("error"));
    }
  }

  async function openDetail(id: string) {
    const next = await api<EventDetail>(`/api/dashboard/events/${id}`);
    setDetail(next);
    window.setTimeout(() => document.getElementById("event-detail")?.scrollIntoView({ behavior: "smooth", block: "start" }), 50);
  }

  async function retry(id: string) {
    await api(`/api/dashboard/events/${id}/retry`, { method: "POST" });
    await load();
    await openDetail(id);
  }

  if (booting) {
    return <><SiteHeader /><p className="shell state">{t("loading")}</p></>;
  }

  if (!user) {
    return (
      <>
        <SiteHeader />
        <main className="shell section" style={{ maxWidth: 460 }}>
          <h1>{t("loginTitle")}</h1>
          <p className="lead">{t("loginLead")}</p>
          <form className="card" onSubmit={login} style={{ marginTop: 16 }}>
            <label>{t("email")}<input name="email" type="email" required defaultValue="operacao@aurora.demo" /></label>
            <label>{t("password")}<input name="password" type="password" required /></label>
            <button className="primary" type="submit">{t("enter")}</button>
            {loginError ? <p className="bad">{loginError}</p> : null}
          </form>
        </main>
      </>
    );
  }

  return (
    <>
      <SiteHeader />
      <main className="shell section">
        <div className="row" style={{ justifyContent: "space-between" }}>
          <div>
            <div className="kicker">{user.email === "operacao@aurora.demo" && locale === "en" ? "Aurora Operations" : user.displayName}</div>
            <h1>{t("navPanel")}</h1>
          </div>
          <button className="ghost" type="button" onClick={async () => { await api("/api/auth/logout", { method: "POST" }); setUser(null); }}>{t("logout")}</button>
        </div>

        <p className="lead">{t("kpis")}</p>
        {loadError ? <p className="bad">{loadError}</p> : null}
        {!kpis && !loadError ? <p className="state">{t("loading")}</p> : null}
        {kpis ? (
          <div className="kpis">
            <article className="panel kpi"><span>{t("leads")}</span><strong>{kpis.leads}</strong></article>
            <article className="panel kpi"><span>{t("paidOrders")}</span><strong>{kpis.paidOrders}</strong></article>
            <article className="panel kpi"><span>{t("processed")}</span><strong>{kpis.processed}</strong></article>
            <article className="panel kpi"><span>{t("dead")}</span><strong>{kpis.dead}</strong></article>
          </div>
        ) : null}
        {series.length > 0 ? <EventChart series={series} title={t("chartTitle")} lead={t("chartLead")} locale={locale} /> : null}

        <div className="row" style={{ marginBottom: 12 }}>
          <button className={`choice ${tab === "events" ? "active" : ""}`} type="button" onClick={() => setTab("events")}>{t("timeline")}</button>
          <button className={`choice ${tab === "leads" ? "active" : ""}`} type="button" onClick={() => setTab("leads")}>{t("leads")}</button>
          <button className={`choice ${tab === "orders" ? "active" : ""}`} type="button" onClick={() => setTab("orders")}>{t("orders")}</button>
        </div>

        {tab === "events" ? (
          <>
            <div className="filters">
              <label>{t("status")}
                <select value={status} onChange={(e) => setStatus(e.target.value)}>
                  <option value="">{t("all")}</option>
                  <option value="QUEUED">{labelFor("QUEUED", locale)}</option>
                  <option value="PROCESSED">{labelFor("PROCESSED", locale)}</option>
                  <option value="RETRYING">{labelFor("RETRYING", locale)}</option>
                  <option value="DEAD">{labelFor("DEAD", locale)}</option>
                </select>
              </label>
              <label>{t("type")}
                <select value={type} onChange={(e) => setType(e.target.value)}>
                  <option value="">{t("all")}</option>
                  <option value="lead.captured">{labelFor("lead.captured", locale)}</option>
                  <option value="payment.paid">{labelFor("payment.paid", locale)}</option>
                </select>
              </label>
            </div>
            {events.length === 0 ? <p className="state">{t("empty")}</p> : (
              <div className="table-wrap">
                <table>
                  <thead><tr><th>{t("type")}</th><th>{t("reference")}</th><th>{t("status")}</th><th>{t("when")}</th><th>{t("attempts")}</th><th></th></tr></thead>
                  <tbody>
                    {events.map((event) => (
                      <tr key={event.id}>
                        <td><button className="ghost" type="button" onClick={() => openDetail(event.id)}>{labelFor(event.eventType, locale)}</button></td>
                        <td>{event.reference ?? event.correlationId}</td>
                        <td><span className={`badge ${event.status}`}>{labelFor(event.status, locale)}</span></td>
                        <td>{formatWhen(event.createdAt, locale)}</td>
                        <td>{event.attemptCount}/{event.maxAttempts}</td>
                        <td>{event.status === "DEAD" || event.status === "RETRYING" ? <button className="primary" type="button" onClick={() => retry(event.id)}>{t("retry")}</button> : null}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            {detail ? (
              <section className="panel detail" id="event-detail">
                <h2>{labelFor(detail.event.eventType, locale)}</h2>
                <p>{detail.event.reference ?? detail.event.correlationId} · {labelFor(detail.event.status, locale)} · {formatWhen(detail.event.createdAt, locale)}</p>
                <p>{detail.event.lastError}</p>
                <h3>{t("payload")}</h3>
                <pre>{detail.payload}</pre>
                <h3>{t("attempts")}</h3>
                {detail.attempts.length === 0 ? <p className="state">{t("empty")}</p> : detail.attempts.map((attempt) => (
                  <p key={attempt.attemptNumber}>#{attempt.attemptNumber} · {labelFor(attempt.status, locale)} · {formatWhen(attempt.startedAt, locale)} · {attempt.errorMessage ?? t("noError")}</p>
                ))}
              </section>
            ) : null}
          </>
        ) : null}

        {tab === "leads" ? (
          leads.length === 0 ? <p className="state">{t("empty")}</p> : (
            <div className="table-wrap"><table><thead><tr><th>{t("name")}</th><th>{t("email")}</th><th>{t("when")}</th></tr></thead>
              <tbody>{leads.map((lead) => <tr key={lead.id}><td>{lead.name}</td><td>{lead.email}</td><td>{formatWhen(lead.createdAt, locale)}</td></tr>)}</tbody>
            </table></div>
          )
        ) : null}

        {tab === "orders" ? (
          orders.length === 0 ? <p className="state">{t("empty")}</p> : (
            <div className="table-wrap"><table><thead><tr><th>{t("order")}</th><th>{t("name")}</th><th>{t("status")}</th><th>{t("amount")}</th></tr></thead>
              <tbody>{orders.map((order) => <tr key={order.id}><td>{order.publicCode}</td><td>{order.customerName}</td><td>{labelFor(order.status, locale)} · {labelFor(order.paymentMethod, locale)}</td><td>{formatMoney(order.amountCents, "BRL", locale)}</td></tr>)}</tbody>
            </table></div>
          )
        ) : null}
      </main>
    </>
  );
}

function EventChart({ series, title, lead, locale }: { series: DayBucket[]; title: string; lead: string; locale: "pt-BR" | "en" }) {
  const peak = Math.max(1, ...series.map((day) => day.total));
  return (
    <section className="panel chart">
      <h2>{title}</h2>
      <p className="lead">{lead}</p>
      <div className="chart-bars" role="img" aria-label={title}>
        {series.map((day) => (
          <div className="chart-col" key={day.day} title={`${day.day}: ${day.total}`}>
            <b className="chart-count">{day.total || ""}</b>
            <div className="chart-stack" style={{ height: `${Math.max(8, (day.total / peak) * 78)}px` }}>
              <span style={{ height: `${(day.processed / Math.max(day.total, 1)) * 100}%`, background: "#1f6b45" }} />
              <span style={{ height: `${(day.retrying / Math.max(day.total, 1)) * 100}%`, background: "#b85c38" }} />
              <span style={{ height: `${(day.dead / Math.max(day.total, 1)) * 100}%`, background: "#8f2d2d" }} />
              <span style={{ height: `${(day.queued / Math.max(day.total, 1)) * 100}%`, background: "#8a8175" }} />
            </div>
            <small>{new Intl.DateTimeFormat(locale, { day: "2-digit", month: "2-digit", timeZone: "America/Sao_Paulo" }).format(new Date(`${day.day}T12:00:00-03:00`))}</small>
          </div>
        ))}
      </div>
      <div className="legend">
        <span><i style={{ background: "#1f6b45" }} />{labelFor("PROCESSED", locale)}</span>
        <span><i style={{ background: "#b85c38" }} />{labelFor("RETRYING", locale)}</span>
        <span><i style={{ background: "#8f2d2d" }} />{labelFor("DEAD", locale)}</span>
        <span><i style={{ background: "#8a8175" }} />{labelFor("QUEUED", locale)}</span>
      </div>
    </section>
  );
}

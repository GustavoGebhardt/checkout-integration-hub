"use client";

import type { ReactNode } from "react";
import { NoData } from "@/components/Frame";
import { formatMoney, formatNumber, formatWhen } from "@/lib/format";
import { useI18n } from "@/lib/i18n";
import type { Lead, Order } from "@/lib/types";
import { usePages } from "@/lib/usePages";

export function Sales() {
  const { t, locale } = useI18n();
  const orders = usePages<Order>("/api/dashboard/orders");
  return (
    <Records list={orders} title={t.salesTitle(formatNumber(orders.total, locale), orders.total === 1)} empty={t.noSales}>
      {(order, now) => (
        <div className="row sale-row">
          <span className="soft">{formatWhen(order.createdAt, now, locale)}</span>
          <b>{order.customerName}</b>
          <span className="soft extra">{order.customerEmail}</span>
          <span className="soft extra">{order.publicCode}</span>
          <span className={`state ${order.status === "FAILED" ? "coral" : "soft"}`}>
            {t.orderStatus[order.status] ?? order.status}, {t.methods[order.paymentMethod]}
          </span>
          <span>{formatMoney(order.amountCents, locale, order.currency)}</span>
        </div>
      )}
    </Records>
  );
}

export function Contacts() {
  const { t, locale } = useI18n();
  const leads = usePages<Lead>("/api/dashboard/leads");
  return (
    <Records list={leads} title={t.contactsTitle(formatNumber(leads.total, locale), leads.total === 1)} empty={t.noContacts}>
      {(lead, now) => (
        <div className="row contact-row">
          <span className="soft">{formatWhen(lead.createdAt, now, locale)}</span>
          <b>{lead.name}</b>
          <a className="soft link" href={`mailto:${lead.email}`}>{lead.email}</a>
        </div>
      )}
    </Records>
  );
}

function Records<T extends { id: string }>({ list, title, empty, children }: {
  list: ReturnType<typeof usePages<T>>;
  title: string;
  empty: string;
  children: (row: T, now: number) => ReactNode;
}) {
  const { t } = useI18n();
  if (!list.rows) return <NoData error={list.error} onRetry={list.refresh} />;
  const now = Date.now();
  return (
    <div className="panel-body" style={{ marginTop: 0 }}>
      <div className="panel-head"><h1 className="display">{list.rows.length ? title : empty}</h1></div>
      {list.error && <p className="coral" role="status">{list.error}</p>}
      <ul className="list" style={{ marginTop: "2rem" }}>
        {list.rows.map((row) => <li key={row.id}>{children(row, now)}</li>)}
      </ul>
      {list.loadMore && <button type="button" className="btn quiet" style={{ marginTop: "1.5rem" }} disabled={list.pending} onClick={list.loadMore}>{t.loadMore}</button>}
    </div>
  );
}

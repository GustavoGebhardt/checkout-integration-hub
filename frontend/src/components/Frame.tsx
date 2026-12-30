"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { useI18n } from "@/lib/i18n";

export function Topbar({ items, children }: { items: { href: string; label: string }[]; children?: ReactNode }) {
  const { t, toggle } = useI18n();
  const pathname = usePathname();
  return (
    <header className="topbar gutter">
      <Link href="/" className="brand">Aurora Hub</Link>
      <nav aria-label={t.menu}>
        {items.map(({ href, label }) => (
          <Link key={href} href={href} aria-current={pathname === href ? "page" : undefined}>{label}</Link>
        ))}
      </nav>
      <div className="end">
        {children}
        <button type="button" onClick={toggle}>{t.language}</button>
      </div>
    </header>
  );
}

export function PublicTopbar() {
  const { t } = useI18n();
  return <Topbar items={[{ href: "/", label: t.course }, { href: "/checkout", label: t.checkout }, { href: "/dashboard", label: t.panel }]} />;
}

/** The public pages: the course, its checkout and the way into the panel. */
export function PublicFrame({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  return (
    <>
      <PublicTopbar />
      <main>{children}</main>
      <footer className="foot gutter">{t.footer}</footer>
    </>
  );
}

/** What a screen shows while it has no data: waiting for the first answer, or why there is none. */
export function NoData({ error, onRetry }: { error: string | null; onRetry: () => void }) {
  const { t } = useI18n();
  if (!error) return <p className="soft" role="status" style={{ paddingBlock: "3rem" }}>{t.loading}</p>;
  return (
    <div role="alert" style={{ paddingBlock: "3rem" }}>
      <p className="heading">{error}</p>
      <button type="button" className="btn quiet" style={{ marginTop: "1rem" }} onClick={onRetry}>{t.retryLoad}</button>
    </div>
  );
}

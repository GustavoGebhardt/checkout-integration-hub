"use client";

import Link from "next/link";
import { useI18n } from "@/lib/i18n";

export function SiteHeader() {
  const { t, toggle } = useI18n();
  return (
    <header className="shell topbar">
      <Link href="/" className="brand">
        <strong>{t("brand")}</strong>
        <span>{t("demoNote")}</span>
      </Link>
      <nav className="nav">
        <Link href="/#programa">{t("navCourse")}</Link>
        <Link href="/checkout">{t("navCheckout")}</Link>
        <Link href="/dashboard">{t("navPanel")}</Link>
        <button className="lang" type="button" onClick={toggle}>{t("lang")}</button>
      </nav>
    </header>
  );
}

"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useI18n } from "@/lib/i18n";

export function SiteHeader() {
  const { t, toggle } = useI18n();
  const pathname = usePathname();
  return (
    <header className="shell topbar">
      <Link href="/" className="brand">
        <strong>{t("brand")}</strong>
        <span>{t("demoNote")}</span>
      </Link>
      <nav className="nav">
        <Link className={pathname === "/" ? "active" : ""} href="/#programa">{t("navCourse")}</Link>
        <Link className={pathname === "/checkout" ? "active" : ""} href="/checkout">{t("navCheckout")}</Link>
        <Link className={pathname === "/dashboard" ? "active" : ""} href="/dashboard">{t("navPanel")}</Link>
        <button className="lang" type="button" onClick={toggle}>{t("lang")}</button>
      </nav>
    </header>
  );
}

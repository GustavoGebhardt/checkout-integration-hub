"use client";

import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from "react";
import { Curtain } from "@/components/Curtain";
import { NoData, PublicTopbar, Topbar } from "@/components/Frame";
import { api, errorText, RequestError, SESSION_EXPIRED } from "@/lib/api";
import { useI18n } from "@/lib/i18n";
import { sampleDay } from "@/lib/light";
import type { User } from "@/lib/types";
import { useAction } from "@/lib/useLive";

const DEMO = { email: "operacao@aurora.demo", password: "AuroraDemo!2026" };

/** Signs in once for the three panel pages. The session itself is an HttpOnly cookie the page cannot read. */
export default function PanelLayout({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const [user, setUser] = useState<User | null | undefined>(undefined);
  const [error, setError] = useState<string | null>(null);

  const restore = useCallback(() => {
    api<User>("/api/auth/me").then(setUser).catch((failure: unknown) => {
      // Only a refusal means signed out. A server that does not answer says nothing about the session.
      if (failure instanceof RequestError && failure.status === 401) setUser(null);
      else setError(errorText(failure));
    });
  }, []);

  useEffect(() => {
    restore();
    const end = () => setUser(null);
    window.addEventListener(SESSION_EXPIRED, end);
    return () => window.removeEventListener(SESSION_EXPIRED, end);
  }, [restore]);

  async function logout() {
    await api("/api/auth/logout", { method: "POST" }).catch(() => undefined);
    setUser(null);
  }

  if (user === undefined) return <main className="gutter"><NoData error={error} onRetry={() => { setError(null); restore(); }} /></main>;
  if (user === null) return <SignIn onSignedIn={setUser} />;

  return (
    <>
      <Topbar items={[{ href: "/dashboard", label: t.events }, { href: "/dashboard/vendas", label: t.sales }, { href: "/dashboard/contatos", label: t.contacts }]}>
        <span className="who" style={{ alignSelf: "center" }}>{user.displayName}</span>
        <button type="button" onClick={logout}>{t.logout}</button>
      </Topbar>
      <main className="gutter">{children}</main>
    </>
  );
}

function SignIn({ onSignedIn }: { onSignedIn: (user: User) => void }) {
  const { t } = useI18n();
  const { run, pending, error } = useAction();

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    await run(async () => {
      const session = await api<{ user: User }>("/api/auth/login", {
        method: "POST",
        body: JSON.stringify({ email: form.get("email"), password: form.get("password") }),
      });
      onSignedIn(session.user);
    });
  }

  return (
    <>
      <PublicTopbar />
      <main className="gutter">
        <Curtain lights={sampleDay} height={230} phoneHeight={150} />
        <form className="gate stack" onSubmit={submit}>
          <div>
            <h1 className="title">{t.signInTitle}</h1>
            <p className="soft" style={{ marginTop: "0.5rem" }}>{t.signInLead}</p>
          </div>
          <label className="field"><span>{t.email}</span><input className="input" name="email" type="email" autoComplete="username" required defaultValue={DEMO.email} /></label>
          <label className="field"><span>{t.password}</span><input className="input" name="password" type="password" autoComplete="current-password" required defaultValue={DEMO.password} /></label>
          <button className="btn" type="submit" disabled={pending}>{t.signIn}</button>
          {error && <p className="coral" role="alert">{error}</p>}
        </form>
      </main>
    </>
  );
}

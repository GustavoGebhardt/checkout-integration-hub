import type { Locale } from "./i18n";

const TIME_ZONE = "America/Sao_Paulo";

export function formatMoney(cents: number, locale: Locale, currency = "BRL"): string {
  return new Intl.NumberFormat(locale, { style: "currency", currency }).format(cents / 100);
}

export function formatNumber(value: number, locale: Locale): string {
  return new Intl.NumberFormat(locale).format(value);
}

export function formatTime(when: string | number, locale: Locale): string {
  return new Intl.DateTimeFormat(locale, { timeZone: TIME_ZONE, hour: "2-digit", minute: "2-digit", hourCycle: "h23" })
    .format(new Date(when));
}

export function formatDay(when: string | number, locale: Locale): string {
  return new Intl.DateTimeFormat(locale, { timeZone: TIME_ZONE, day: "numeric", month: "short" })
    .format(new Date(when))
    .replace(" de ", " ")
    .replace(".", "");
}

/** Today shows only the hour; any other day comes first. */
export function formatWhen(when: string, now: number, locale: Locale): string {
  const day = formatDay(when, locale);
  return day === formatDay(now, locale) ? formatTime(when, locale) : `${day}, ${formatTime(when, locale)}`;
}

/** "1,8 s", "42 s", "3 min", "15 h". */
export function formatDuration(ms: number, locale: Locale): string {
  const seconds = Math.max(0, ms) / 1000;
  if (seconds < 10) {
    return `${new Intl.NumberFormat(locale, { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(seconds)} s`;
  }
  if (seconds < 60) return `${Math.round(seconds)} s`;
  if (seconds < 3600) return `${Math.round(seconds / 60)} min`;
  return `${Math.round(seconds / 3600)} h`;
}

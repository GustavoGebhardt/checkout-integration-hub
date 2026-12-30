"use client";

import { useSearchParams } from "next/navigation";
import { useMemo, useRef, useState } from "react";
import { Curtain } from "@/components/Curtain";
import { NoData } from "@/components/Frame";
import { api } from "@/lib/api";
import { formatDay, formatDuration, formatMoney, formatNumber, formatTime, formatWhen } from "@/lib/format";
import { useI18n, type Locale } from "@/lib/i18n";
import { durationMs, stepsOf, ticks, toLight, toneOf, type Tone } from "@/lib/light";
import type { Messages } from "@/lib/messages";
import type { EventDetail, Timeline, Trace } from "@/lib/types";
import { useAction, useLive } from "@/lib/useLive";

/** A week is a much larger answer that changes little, so it is read less often. */
const PERIODS = { day: { hours: 24, everyMs: 4000 }, week: { hours: 24 * 7, everyMs: 30_000 } } as const;
/** Within a day the hour alone says when. */
const DAY_MS = 24 * 3_600_000;
const FIRST_ROWS = 6;
const MORE_ROWS = 20;

export function Events() {
  const { t, locale } = useI18n();
  const [period, setPeriod] = useState<keyof typeof PERIODS>("day");
  const { data, error, refresh } = useLive<Timeline>(`/api/dashboard/timeline?hours=${PERIODS[period].hours}`, PERIODS[period].everyMs);
  const [chosenId, setChosenId] = useState<string | null>(null);
  const order = useSearchParams().get("pedido");
  const detail = useRef<HTMLElement>(null);
  const [now, from] = data ? [Date.parse(data.to), Date.parse(data.from)] : [0, 0];
  const lights = useMemo(() => data?.events.map((event) => toLight(event, from, now)) ?? [], [data, from, now]);

  if (!data) return <NoData error={error} onRetry={refresh} />;

  const { events, stopped } = data;
  const everything = [...events, ...stopped];
  // The order the reader came to see, then what needs someone, until they pick something else.
  const selectedId = chosenId ?? everything.find((event) => event.reference === order)?.id ?? null;
  const chosen = everything.find((event) => event.id === selectedId) ?? stopped[0] ?? null;
  const delivered = events.filter((event) => event.status === "PROCESSED").length;
  const moving = events.filter((event) => toneOf(event) === "moving").length;
  const sameStep = stopped.every((event) => event.failedStep === stopped[0].failedStep);

  function selectRow(id: string) {
    setChosenId(id);
    // In one column the detail sits above the list, out of sight.
    if (window.matchMedia("(width < 60rem)").matches) detail.current?.scrollIntoView({ block: "start" });
  }

  return (
    <>
      <div className="panel-head">
        <h1 className="display">
          {t.delivered(formatNumber(delivered, locale), delivered === 1)}
          {moving > 0 && <> {t.onTheWay(moving)}</>}
          <br />
          {stopped.length > 0
            ? <span className="coral">{t.stoppedAt(stopped.length, sameStep ? (stopped[0].failedStep ?? null) : null)}</span>
            : <span className="soft">{t.noneStopped}</span>}
        </h1>
        <div>
          <div className="words" role="group" aria-label={t.period}>
            {(["day", "week"] as const).map((option) => (
              <button key={option} type="button" aria-pressed={period === option} onClick={() => setPeriod(option)}>{t[option]}</button>
            ))}
          </div>
          <p className="legend">{t.legend}</p>
        </div>
      </div>
      {error && <p className="coral" role="status">{t.staleData}</p>}
      <Curtain
        lights={lights}
        height={350}
        selectedId={selectedId}
        onSelect={setChosenId}
        label={t.chart}
        tag={(id) => {
          const event = events.find((item) => item.id === id);
          return event && `${event.name ?? event.reference ?? t.someone}, ${formatTime(event.createdAt, locale)}, ${outcome(event, t, locale)}`;
        }}
      />
      <div className="axis" aria-hidden>
        {ticks(from, now).map(({ at, time }) => (
          <span key={time} className={at > 0.8 ? "wide" : undefined} style={{ left: `${at * 100}%` }}>{period === "day" ? formatTime(time, locale) : formatDay(time, locale)}</span>
        ))}
        <span>{t.now}</span>
      </div>
      <div className="split panel-body">
        <section ref={detail} className="stay" aria-live="polite">
          {chosen ? <Detail key={chosen.id} event={chosen} onReplayed={() => { setChosenId(chosen.id); refresh(); }} /> : (
            <>
              <h2 className="heading">{events.length ? t.allClear : t.noEvents}</h2>
              <p className="soft" style={{ marginTop: "0.4rem", maxWidth: "40ch" }}>{events.length ? t.allClearText : t.noEventsText}</p>
            </>
          )}
        </section>
        <List events={events} stopped={stopped} now={now} selectedId={selectedId} onSelect={selectRow} />
      </div>
    </>
  );
}

function outcome(event: Trace, t: Messages, locale: Locale): string {
  const tone = toneOf(event);
  if (tone === "stopped" || tone === "moving") return t.statusShort[tone];
  const duration = formatDuration(durationMs(event) ?? 0, locale);
  return tone === "repeated" ? `${duration}, ${t.nth(event.attemptCount)}` : duration;
}

function Detail({ event, onReplayed }: { event: Trace; onReplayed: () => void }) {
  const { t, locale } = useI18n();
  const { run, pending, error } = useAction();
  const detail = useLive<EventDetail>(`/api/dashboard/events/${event.id}`, event.status === "PROCESSED" ? 60_000 : 2000);
  const tone = toneOf(event);
  const step = event.failedStep ?? null;
  const subject = t.subject(event.eventType, event.name ?? event.reference ?? t.someone);
  const finished = event.completedAt ?? event.createdAt;

  const title = tone === "stopped" ? t.stoppedTitle(subject, step)
    : tone === "moving" ? t.movingTitle(subject)
    : t.deliveredTitle(subject, formatDuration(durationMs(event) ?? 0, locale));
  const text = tone === "stopped" ? t.stoppedText(step, event.attemptCount, formatTime(finished, locale))
    : tone === "moving" ? t.movingText(event.attemptCount)
    : t.deliveredText(event.attemptCount);

  async function replay() {
    if (await run(() => api(`/api/dashboard/events/${event.id}/retry`, { method: "POST" }))) onReplayed();
  }

  return (
    <>
      <h2 className="heading">{title}</h2>
      <p className="soft" style={{ marginTop: "0.4rem", maxWidth: "44ch" }}>
        {event.amountCents !== undefined && `${t.paidText(formatMoney(event.amountCents, locale))} `}{text}
      </p>
      <ol className="path">
        {stepsOf(event).map(({ step: name, state }) => (
          <li key={name} className={state}>{t.steps[name]}<span>{t.stepStates[state]}</span></li>
        ))}
      </ol>
      {(tone === "stopped" || event.status === "RETRYING") && (
        <button type="button" className="btn" style={{ marginTop: "1.25rem" }} disabled={pending} onClick={replay}>
          {pending ? t.replaying : tone === "stopped" ? t.replay : t.replayNow}
        </button>
      )}
      {error && <p className="coral" role="alert" style={{ marginTop: "0.75rem" }}>{error}</p>}
      {detail.data && (
        <details className="disclosure">
          <summary className="link">{t.attempts} ({detail.data.attempts.length})</summary>
          <ol className="attempts">
            {/* A replay starts counting from one again, so the number alone does not name an attempt. */}
            {detail.data.attempts.map((attempt) => (
              <li key={attempt.startedAt}>
                <span className="soft">{formatTime(attempt.startedAt, locale)}</span>
                <span>{t.attemptResults[attempt.status] ?? attempt.status}{attempt.errorMessage && <span className="soft">. {attempt.errorMessage}</span>}</span>
              </li>
            ))}
          </ol>
          <p className="soft" style={{ marginTop: "1rem" }}>{t.payload}</p>
          <pre tabIndex={0}>{pretty(detail.data.payload)}</pre>
        </details>
      )}
    </>
  );
}

function pretty(json: string): string {
  try {
    return JSON.stringify(JSON.parse(json), null, 2);
  } catch {
    return json;
  }
}

type Filter = "all" | "repeated" | "stopped";
const WANTED: Record<Filter, (tone: Tone) => boolean> = {
  all: () => true,
  repeated: (tone) => tone === "repeated",
  stopped: (tone) => tone === "stopped",
};

function List({ events, stopped, now, selectedId, onSelect }: { events: Trace[]; stopped: Trace[]; now: number; selectedId: string | null; onSelect: (id: string) => void }) {
  const { t, locale } = useI18n();
  const [filter, setFilter] = useState<Filter>("all");
  const [limit, setLimit] = useState(FIRST_ROWS);
  const found = filter === "stopped" ? stopped : events.filter((event) => WANTED[filter](toneOf(event))).reverse();
  const more = Math.min(MORE_ROWS, found.length - limit);

  return (
    <section>
      <div className="toolbar">
        <div className="words" role="group" aria-label={t.show}>
          {(Object.keys(WANTED) as Filter[]).map((option) => (
            <button key={option} type="button" aria-pressed={filter === option} onClick={() => { setFilter(option); setLimit(FIRST_ROWS); }}>{t.filters[option]}</button>
          ))}
        </div>
      </div>
      {found.length === 0 ? <p className="soft" style={{ paddingBlock: "1.5rem" }}>{t.emptyFilter}</p> : (
        <ul className="list" style={{ marginTop: "0.75rem" }}>
          {found.slice(0, limit).map((event) => {
            const tone = toneOf(event);
            return (
              <li key={event.id}>
                <button type="button" className="row event-row" aria-pressed={event.id === selectedId} onClick={() => onSelect(event.id)}>
                  <span className="soft">{now - Date.parse(event.createdAt) < DAY_MS ? formatTime(event.createdAt, locale) : formatWhen(event.createdAt, now, locale)}</span>
                  <b>{event.name ?? event.reference}</b>
                  <span className="soft">{t.kinds[event.eventType]}{event.method && `, ${t.methods[event.method]}`}</span>
                  <span className={tone === "repeated" ? "amber" : tone === "stopped" ? "coral" : "soft"}>{outcome(event, t, locale)}</span>
                </button>
              </li>
            );
          })}
        </ul>
      )}
      {more > 0 && <button type="button" className="btn quiet" style={{ marginTop: "1.25rem" }} onClick={() => setLimit(limit + more)}>{t.more(more)}</button>}
    </section>
  );
}

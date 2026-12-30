import type { Step, Trace } from "./types";

export type Tone = "delivered" | "repeated" | "stopped" | "moving";

/** One vertical line. `at` is its place in the window and `reach` its height, both from 0 to 1. */
export type Light = { id: string; at: number; reach: number; tone: Tone };

const QUICKEST_S = 0.2;
const SLOWEST_S = 20;
const LOWEST = 0.18;

export function toneOf(trace: Trace): Tone {
  if (trace.status === "DEAD") return "stopped";
  if (trace.status !== "PROCESSED") return "moving";
  return trace.attemptCount > 1 ? "repeated" : "delivered";
}

export function durationMs(trace: Trace): number | null {
  return trace.completedAt ? Date.parse(trace.completedAt) - Date.parse(trace.createdAt) : null;
}

/** The slower the delivery, the taller the line. Logarithmic, so one bad minute does not flatten the day. */
export function reachOf(ms: number): number {
  const seconds = Math.min(SLOWEST_S, Math.max(QUICKEST_S, ms / 1000));
  return LOWEST + (1 - LOWEST) * (Math.log(seconds / QUICKEST_S) / Math.log(SLOWEST_S / QUICKEST_S));
}

export function toLight(trace: Trace, from: number, to: number): Light {
  const tone = toneOf(trace);
  const duration = durationMs(trace);
  return {
    id: trace.id,
    at: (Date.parse(trace.createdAt) - from) / (to - from),
    reach: tone === "stopped" ? 1 : tone === "moving" || duration === null ? 0.5 : reachOf(duration),
    tone,
  };
}

/** The steps an event goes through, and how far this one got. */
export function stepsOf(trace: Trace): { step: Step; state: "done" | "failed" | "ahead" }[] {
  const steps: Step[] = trace.eventType === "payment.paid" ? ["CRM", "INVOICE", "EMAIL"] : ["CRM", "EMAIL"];
  if (trace.status === "PROCESSED") return steps.map((step) => ({ step, state: "done" }));
  const failedAt = trace.failedStep ? steps.indexOf(trace.failedStep) : -1;
  return steps.map((step, index) => ({
    step,
    state: index < failedAt ? "done" : index === failedAt ? "failed" : "ahead",
  }));
}

/** Clock marks under the window: every four hours for a day, every midnight for longer. */
export function ticks(from: number, to: number): { at: number; time: number }[] {
  const HOUR = 3_600_000;
  const SAO_PAULO = 3 * HOUR;
  const every = to - from > 30 * HOUR ? 24 * HOUR : 4 * HOUR;
  const marks = [];
  for (let time = Math.ceil((from - SAO_PAULO) / every) * every + SAO_PAULO; time < to; time += every) {
    marks.push({ at: (time - from) / (to - from), time });
  }
  // The right end is labelled "now"; a mark too close to it, or cut by the left edge, would be unreadable.
  return marks.filter((mark) => mark.at < 0.93 && mark.at > 0.02);
}

/** A made-up day for the sales and sign-in pages, the same on every visit. The broken line sits at `STOPPED_AT`. */
export const STOPPED_AT = 0.62;
export const sampleDay: Light[] = (() => {
  let seed = 7;
  const random = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  const lights: Light[] = Array.from({ length: 214 }, (_, index) => {
    const at = random();
    const repeated = random() < 0.07;
    return {
      id: `sample-${index}`,
      at,
      reach: repeated ? 0.72 + random() * 0.2 : 0.2 + random() * 0.25 + (Math.sin(at * 9) + Math.sin(at * 23 + 1) + 2) * 0.09,
      tone: repeated ? "repeated" : "delivered",
    } satisfies Light;
  });
  return lights.filter((light) => Math.abs(light.at - STOPPED_AT) > 0.008);
})();

import { describe, expect, it } from "vitest";
import { reachOf, stepsOf, ticks, toLight, toneOf } from "./light";
import type { Trace } from "./types";

const HOUR = 3_600_000;
const FROM = Date.parse("2026-12-29T02:30:00Z");

function trace(change: Partial<Trace>): Trace {
  return {
    id: "1",
    eventType: "payment.paid",
    status: "PROCESSED",
    attemptCount: 1,
    createdAt: "2026-12-29T14:30:00Z",
    completedAt: "2026-12-29T14:30:02Z",
    ...change,
  };
}

describe("a line of light", () => {
  it("stands where the event happened in the window", () => {
    expect(toLight(trace({}), FROM, FROM + 24 * HOUR).at).toBe(0.5);
  });

  it("grows with the time the delivery took and never leaves the frame", () => {
    expect(reachOf(6000)).toBeGreaterThan(reachOf(1800));
    expect(reachOf(15 * HOUR)).toBe(1);
    expect(reachOf(0)).toBeGreaterThan(0);
  });

  it("tells delivered, repeated, stopped and moving apart", () => {
    expect(toneOf(trace({}))).toBe("delivered");
    expect(toneOf(trace({ attemptCount: 3 }))).toBe("repeated");
    expect(toneOf(trace({ status: "DEAD" }))).toBe("stopped");
    expect(toneOf(trace({ status: "RETRYING", attemptCount: 2 }))).toBe("moving");
  });
});

describe("the steps of an event", () => {
  it("shows what was done before the failure", () => {
    expect(stepsOf(trace({ status: "DEAD", failedStep: "INVOICE" })).map((item) => item.state)).toEqual(["done", "failed", "ahead"]);
  });

  it("has no receipt for a contact", () => {
    expect(stepsOf(trace({ eventType: "lead.captured" })).map((item) => item.step)).toEqual(["CRM", "EMAIL"]);
  });
});

describe("clock marks", () => {
  it("fall on São Paulo hours and leave room for the end label", () => {
    const marks = ticks(FROM, FROM + 24 * HOUR);
    expect(new Date(marks[0].time).toISOString()).toBe("2026-12-29T03:00:00.000Z");
    expect(marks.every((mark) => mark.at < 0.93)).toBe(true);
  });
});

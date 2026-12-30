import { describe, expect, it } from "vitest";
import { formatDuration, formatMoney, formatTime, formatWhen } from "./format";

describe("format", () => {
  it("writes cents as reais", () => {
    expect(formatMoney(49700, "pt-BR")).toMatch(/^R\$\s497,00$/);
  });

  it("uses the time of São Paulo, from 00 to 23", () => {
    expect(formatTime("2026-12-20T15:02:00Z", "pt-BR")).toBe("12:02");
    expect(formatTime("2026-12-20T03:00:00Z", "en")).toBe("00:00");
  });

  it("names the day only when it is not today", () => {
    const now = Date.parse("2026-12-29T20:00:00Z");
    expect(formatWhen("2026-12-29T15:00:00Z", now, "pt-BR")).toBe("12:00");
    expect(formatWhen("2026-12-20T15:00:00Z", now, "pt-BR")).toBe("20 dez, 12:00");
  });

  it("picks the unit of a duration", () => {
    expect(formatDuration(1849, "pt-BR")).toBe("1,8 s");
    expect(formatDuration(37_265, "pt-BR")).toBe("37 s");
    expect(formatDuration(180_000, "en")).toBe("3 min");
    expect(formatDuration(54_000_000, "en")).toBe("15 h");
  });
});

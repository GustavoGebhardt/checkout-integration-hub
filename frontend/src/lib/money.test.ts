import { describe, expect, it } from "vitest";
import { formatMoney, formatWhen } from "./money";

describe("formatMoney", () => {
  it("formats BRL cents for the sales page", () => {
    expect(formatMoney(49700)).toContain("497");
  });
});

describe("formatWhen", () => {
  it("renders timestamps in America/Sao_Paulo", () => {
    expect(formatWhen("2026-12-20T15:02:00Z", "pt-BR")).toContain("12:02");
  });
});

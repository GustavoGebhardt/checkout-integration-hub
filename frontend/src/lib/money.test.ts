import { describe, expect, it } from "vitest";
import { formatMoney } from "./money";

describe("formatMoney", () => {
  it("formats BRL cents for the sales page", () => {
    expect(formatMoney(49700)).toContain("497");
  });
});

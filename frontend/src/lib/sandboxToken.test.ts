import { describe, expect, it } from "vitest";
import { createSandboxToken } from "./sandboxToken";

describe("createSandboxToken", () => {
  it("returns a token that does not contain the card number or CVV", () => {
    const issued = createSandboxToken({
      holder: "Helena Prado",
      number: "4242 4242 4242 4242",
      expiry: "12/30",
      cvv: "123",
    });
    expect(issued.token.startsWith("sbx1.visa.4242.ok.")).toBe(true);
    expect(issued.token).not.toContain("4242424242424242");
    expect(issued.token).not.toContain("123");
    expect(issued.last4).toBe("4242");
  });

  it("marks a card ending in 0002 as declined", () => {
    const issued = createSandboxToken({
      holder: "Helena Prado",
      number: "4000000000000002",
      expiry: "12/30",
      cvv: "123",
    });
    expect(issued.token).toContain(".0002.no.");
  });
});

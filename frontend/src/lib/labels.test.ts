import { describe, expect, it } from "vitest";
import { labelFor } from "./labels";

describe("labelFor", () => {
  it("translates dashboard enums in Portuguese", () => {
    expect(labelFor("DEAD", "pt-BR")).toBe("Falha definitiva");
    expect(labelFor("payment.paid", "pt-BR")).toBe("Pagamento confirmado");
    expect(labelFor("CARD", "pt-BR")).toBe("Cartão");
    expect(labelFor("STARTED", "pt-BR")).toBe("Iniciada");
  });
});

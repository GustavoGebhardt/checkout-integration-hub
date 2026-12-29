import { describe, expect, it } from "vitest";
import { RequestError } from "./api";

describe("RequestError", () => {
  it("keeps the API error code", () => {
    const error = new RequestError(401, "UNAUTHORIZED", "Autenticação necessária.");
    expect(error.code).toBe("UNAUTHORIZED");
    expect(error.status).toBe(401);
  });
});

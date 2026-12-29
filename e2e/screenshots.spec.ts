import { test } from "@playwright/test";
import path from "node:path";

const shots = path.resolve(__dirname, "../docs/screenshots");

test("capture portfolio screenshots", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto("/");
  await page.getByRole("heading", { name: "Integrações Confiáveis" }).waitFor();
  await page.getByText("R$").first().waitFor();
  await page.screenshot({ path: path.join(shots, "sales-page.png"), fullPage: false });

  await page.goto("/checkout");
  await page.locator('input[name="number"]').waitFor();
  await page.locator('input[name="name"]').fill("Helena Prado");
  await page.locator('input[name="email"]').fill("helena.checkout@example.com");
  await page.locator('input[name="holder"]').fill("Helena Prado");
  await page.locator('input[name="number"]').fill("4242 4242 4242 4242");
  await page.locator('input[name="expiry"]').fill("12/30");
  await page.locator('input[name="cvv"]').fill("123");
  await page.screenshot({ path: path.join(shots, "checkout.png"), fullPage: false });

  await page.goto("/dashboard");
  await page.locator('input[name="password"]').fill("AuroraDemo!2026");
  await page.getByRole("button", { name: "Entrar" }).click();
  await page.getByRole("heading", { name: "Painel" }).waitFor();
  await page.getByRole("heading", { name: "Eventos por dia" }).waitFor();
  await page.getByRole("button", { name: "Pagamento confirmado" }).first().waitFor();
  await page.screenshot({ path: path.join(shots, "dashboard.png"), fullPage: false });

  await page.getByLabel("Status").selectOption("DEAD");
  await page.getByText("AURORA14").waitFor();
  await page.getByRole("button", { name: "Pagamento confirmado" }).first().click();
  await page.getByText("AURORA14").nth(1).waitFor();
  await page.locator("#event-detail").waitFor();
  await page.locator("#event-detail").scrollIntoViewIfNeeded();
  await page.screenshot({ path: path.join(shots, "event-detail.png"), fullPage: false });

  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("/");
  await page.getByRole("heading", { name: "Integrações Confiáveis" }).waitFor();
  await page.getByText("R$").first().waitFor();
  await page.screenshot({ path: path.join(shots, "sales-page-mobile.png"), fullPage: false });
});

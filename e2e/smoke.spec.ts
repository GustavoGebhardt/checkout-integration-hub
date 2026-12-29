import { expect, test } from "@playwright/test";

test("lead, card checkout, and dashboard timeline", async ({ page }) => {
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Integrações Confiáveis" })).toBeVisible();

  await page.locator('input[name="name"]').fill("Nina Alves");
  await page.locator('input[name="email"]').fill("nina.smoke@example.com");
  await page.locator('input[name="consent"]').check();
  await page.getByRole("button", { name: "Quero receber" }).click();
  await expect(page.getByText("Contato registrado")).toBeVisible();

  await page.goto("/checkout");
  await page.locator('input[name="name"]').fill("Nina Alves");
  await page.locator('input[name="email"]').fill("nina.smoke@example.com");
  await page.locator('input[name="holder"]').fill("Nina Alves");
  await page.locator('input[name="number"]').fill("4242424242424242");
  await page.locator('input[name="expiry"]').fill("12/30");
  await page.locator('input[name="cvv"]').fill("123");
  await page.getByRole("button", { name: "Pagar" }).click();
  await expect(page.getByRole("heading", { name: "Pagamento confirmado" })).toBeVisible({ timeout: 30_000 });

  await page.goto("/dashboard");
  await page.locator('input[name="password"]').fill("AuroraDemo!2026");
  await page.getByRole("button", { name: "Entrar" }).click();
  await expect(page.getByRole("heading", { name: "Painel" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Eventos por dia" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Pagamento confirmado" }).first()).toBeVisible({ timeout: 20_000 });
});

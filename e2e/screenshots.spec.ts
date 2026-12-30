import path from "node:path";
import { expect, test } from "@playwright/test";

const shot = (name: string) => ({ path: path.resolve(__dirname, "../docs/screenshots", `${name}.png`) });

test("capture portfolio screenshots", async ({ page }) => {
  await page.goto("/");
  await page.getByText("R$").first().waitFor();
  await page.waitForTimeout(1500);
  await page.screenshot(shot("sales-page"));

  await page.goto("/checkout");
  await page.getByLabel("Nome", { exact: true }).fill("Helena Prado");
  await page.getByLabel("E-mail", { exact: true }).fill("helena.checkout@example.com");
  await page.getByRole("button", { name: "Preencher com cartão de teste" }).click();
  await page.getByRole("radio", { name: /Falhar e insistir/ }).check();
  await page.evaluate(() => { (document.activeElement as HTMLElement).blur(); window.scrollTo(0, 0); });
  await page.waitForTimeout(1500);
  await page.screenshot(shot("checkout"));

  await page.goto("/dashboard");
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page.getByRole("heading", { level: 1, name: /entregue/ })).toBeVisible();
  await page.waitForTimeout(2000);
  await page.screenshot(shot("dashboard"));

  await page.getByRole("button", { name: "7 dias" }).click();
  await page.waitForTimeout(2500);
  await page.screenshot(shot("dashboard-week"));

  await page.setViewportSize({ width: 390, height: 844 });
  await page.getByRole("button", { name: "24 horas" }).click();
  await page.waitForTimeout(2000);
  await page.screenshot(shot("dashboard-mobile"));
  await page.goto("/");
  await page.getByText("R$").first().waitFor();
  await page.waitForTimeout(1500);
  await page.screenshot(shot("sales-page-mobile"));
});

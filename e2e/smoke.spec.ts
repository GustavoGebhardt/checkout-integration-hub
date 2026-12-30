import { expect, test } from "@playwright/test";

test("a visitor heals the broken payment and leaves a contact", async ({ page }) => {
  await page.goto("/");
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Um destes pagamentos não chegou.");
  await page.getByRole("button", { name: "Reprocessar" }).click();
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Agora todos chegaram.");

  await page.getByLabel("Nome").fill("Nina Alves");
  await page.getByLabel("E-mail", { exact: true }).fill("nina.smoke@example.com");
  await page.getByLabel("Autorizo o contato").check();
  await page.getByRole("button", { name: "Quero receber" }).click();
  await expect(page.getByText("Contato registrado")).toBeVisible();
});

test("a card payment is confirmed and reaches the panel", async ({ page }) => {
  const customer = `Nina Alves ${Date.now().toString().slice(-5)}`;
  await page.goto("/checkout");
  await page.getByLabel("Nome", { exact: true }).fill(customer);
  await page.getByLabel("E-mail", { exact: true }).fill("nina.smoke@example.com");
  await page.getByRole("button", { name: "Preencher com cartão de teste" }).click();
  await page.getByRole("radio", { name: /Falhar e insistir/ }).check();
  await page.getByRole("button", { name: /^Pagar/ }).click();
  await expect(page.getByRole("heading", { name: "Pagamento confirmado." })).toBeVisible({ timeout: 30_000 });

  await page.getByRole("link", { name: "Ver o traço no painel" }).click();
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page.getByRole("heading", { level: 1, name: /entregue/ })).toBeVisible();

  const row = page.getByRole("button", { name: new RegExp(customer) });
  await expect(row).toContainText("3ª vez", { timeout: 45_000 });
  await row.click();
  await expect(page.getByRole("heading", { name: new RegExp(`A compra de ${customer} chegou em`) })).toBeVisible();

  const menu = page.getByRole("navigation", { name: "Menu principal" });
  await menu.getByRole("link", { name: "Vendas" }).click();
  await expect(page.getByRole("listitem").getByText(customer, { exact: true })).toBeVisible();
  await menu.getByRole("link", { name: "Contatos" }).click();
  await expect(page.getByRole("heading", { level: 1, name: /contatos/ })).toBeVisible();
});

test("a declined card can be followed by Pix", async ({ page }) => {
  await page.goto("/checkout");
  await page.getByLabel("Nome", { exact: true }).fill("Nina Alves");
  await page.getByLabel("E-mail", { exact: true }).fill("nina.smoke@example.com");
  await page.getByRole("button", { name: "Preencher com cartão de teste" }).click();
  await page.getByLabel("Número do cartão").fill("4000000000000002");
  await page.getByRole("button", { name: /^Pagar/ }).click();
  await expect(page.getByText("Pagamento recusado")).toBeVisible({ timeout: 15_000 });

  await page.getByRole("button", { name: "Pix", exact: true }).click();
  await page.getByRole("button", { name: /^Pagar/ }).click();
  await page.getByRole("button", { name: "Confirmar pagamento do Pix" }).click();
  await expect(page.getByRole("heading", { name: "Pagamento confirmado." })).toBeVisible({ timeout: 30_000 });
});

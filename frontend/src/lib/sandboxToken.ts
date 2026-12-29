export type SandboxToken = {
  token: string;
  brand: string;
  last4: string;
};

export function createSandboxToken(input: { holder: string; number: string; expiry: string; cvv: string }): SandboxToken {
  const digits = input.number.replace(/\D/g, "");
  if (!luhn(digits)) {
    throw new Error("Número de cartão inválido.");
  }
  if (!/^\d{3,4}$/.test(input.cvv)) {
    throw new Error("CVV inválido.");
  }
  if (!/^(0[1-9]|1[0-2])\/\d{2}$/.test(input.expiry)) {
    throw new Error("Validade inválida. Use MM/AA.");
  }
  if (!input.holder.trim()) {
    throw new Error("Informe o nome no cartão.");
  }
  const last4 = digits.slice(-4);
  const brand = digits.startsWith("4") ? "visa" : digits.startsWith("5") ? "mastercard" : "card";
  const outcome = last4 === "0002" ? "no" : "ok";
  const nonce = crypto.randomUUID().replace(/-/g, "").slice(0, 12);
  return {
    token: `sbx1.${brand}.${last4}.${outcome}.${nonce}`,
    brand,
    last4,
  };
}

function luhn(digits: string): boolean {
  if (digits.length < 13 || digits.length > 19) return false;
  let sum = 0;
  let alternate = false;
  for (let i = digits.length - 1; i >= 0; i -= 1) {
    let n = digits.charCodeAt(i) - 48;
    if (n < 0 || n > 9) return false;
    if (alternate) {
      n *= 2;
      if (n > 9) n -= 9;
    }
    sum += n;
    alternate = !alternate;
  }
  return sum % 10 === 0;
}

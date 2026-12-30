export type SandboxToken = {
  token: string;
  brand: string;
  last4: string;
};

export type CardField = "number" | "cvv" | "expiry" | "holder";

/** Says which field is wrong; the page has the words, in the language of the reader. */
export class CardError extends Error {
  field: CardField;

  constructor(field: CardField) {
    super(`Invalid card ${field}`);
    this.field = field;
  }
}

/** Runs in the browser, so the card number never reaches the API. */
export function createSandboxToken(input: { holder: string; number: string; expiry: string; cvv: string }): SandboxToken {
  const digits = input.number.replace(/\D/g, "");
  if (!luhn(digits)) {
    throw new CardError("number");
  }
  if (!/^\d{3,4}$/.test(input.cvv)) {
    throw new CardError("cvv");
  }
  if (!/^(0[1-9]|1[0-2])\/\d{2}$/.test(input.expiry)) {
    throw new CardError("expiry");
  }
  if (!input.holder.trim()) {
    throw new CardError("holder");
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

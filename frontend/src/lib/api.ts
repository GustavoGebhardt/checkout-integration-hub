import { readLocale } from "./i18n";
import { messages } from "./messages";

type ApiError = { error?: { code: string; message: string } };

/** Fired when the panel's cookie stops being accepted, so the session can end in one place. */
export const SESSION_EXPIRED = "hub:session-expired";

export class RequestError extends Error {
  status: number;
  code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

/** What to show for any failure. Network errors have a technical message that helps nobody. */
export function errorText(error: unknown): string {
  return error instanceof RequestError ? error.message : messages[readLocale()].requestFailed;
}

/** A proxy in front of the API can answer with an HTML page, which is not worth a parsing error. */
function parse(text: string): unknown {
  try {
    return text ? JSON.parse(text) : null;
  } catch {
    return null;
  }
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set("Content-Type", "application/json");
  const response = await fetch(path, { ...init, headers, credentials: "include" });
  const data = parse(await response.text());
  if (!response.ok) {
    if (response.status === 401 && path.startsWith("/api/dashboard")) window.dispatchEvent(new Event(SESSION_EXPIRED));
    const error = (data as ApiError | null)?.error;
    throw new RequestError(
      response.status,
      error?.code ?? "HTTP_ERROR",
      error?.message ?? messages[readLocale()].requestFailed,
    );
  }
  return data as T;
}

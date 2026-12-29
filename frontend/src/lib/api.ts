export type ApiError = {
  error: { code: string; message: string; details?: { field: string; message: string }[] };
};

export class RequestError extends Error {
  status: number;
  code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export async function api<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    credentials: "include",
    headers: {
      "Content-Type": "application/json",
      ...(init?.headers ?? {}),
    },
  });
  const text = await response.text();
  const data = text ? (JSON.parse(text) as T | ApiError) : ({} as T);
  if (!response.ok) {
    const err = data as ApiError;
    throw new RequestError(response.status, err.error?.code ?? "HTTP_ERROR", err.error?.message ?? "Falha na requisição.");
  }
  return data as T;
}

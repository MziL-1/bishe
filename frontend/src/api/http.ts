export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T | null;
}

const TOKEN_KEY = "thesis_token";

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string | null): void {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
}

export async function request<T>(
  path: string,
  init?: RequestInit,
): Promise<T> {
  const headers: Record<string, string> = {
    "content-type": "application/json",
    ...((init?.headers as Record<string, string> | undefined) ?? {}),
  };
  const token = getToken();
  if (token) headers["Authorization"] = "Bearer " + token;
  const response = await fetch(path, { ...init, headers });
  const body = (await response.json()) as ApiResponse<T>;
  if (!response.ok || body.code !== 0) {
    if (response.status === 401) setToken(null);
    throw new Error(body.message || `HTTP ${response.status}`);
  }
  return body.data as T;
}

export interface HealthInfo {
  status: string;
  service: string;
  time: string;
}

export function fetchHealth(): Promise<HealthInfo> {
  return request<HealthInfo>("/api/health");
}

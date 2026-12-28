export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T | null;
}

export async function request<T>(
  path: string,
  init?: RequestInit,
): Promise<T> {
  const response = await fetch(path, {
    headers: { "content-type": "application/json", ...(init?.headers ?? {}) },
    ...init,
  });
  const body = (await response.json()) as ApiResponse<T>;
  if (!response.ok || body.code !== 0) {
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

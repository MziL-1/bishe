import { request, setToken } from "./http";

export interface AuthUser {
  id: number;
  username: string;
  displayName: string;
  roles: string[];
}

export interface AuthResponse {
  token: string;
  user: AuthUser;
}

export async function login(username: string, password: string): Promise<AuthResponse> {
  const result = await request<AuthResponse>("/api/auth/login", {
    method: "POST",
    body: JSON.stringify({ username, password }),
  });
  setToken(result.token);
  return result;
}

export async function register(body: {
  username: string;
  password: string;
  displayName: string;
  email?: string;
  role?: string;
}): Promise<AuthResponse> {
  const result = await request<AuthResponse>("/api/auth/register", {
    method: "POST",
    body: JSON.stringify(body),
  });
  setToken(result.token);
  return result;
}

export function me(): Promise<AuthUser> {
  return request<AuthUser>("/api/auth/me");
}

export async function logout(): Promise<void> {
  try {
    await request<void>("/api/auth/logout", { method: "POST" });
  } finally {
    setToken(null);
  }
}

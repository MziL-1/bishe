import { request } from "./http";

export type DefectStatus =
  | "PENDING_TRIAGE"
  | "TRIAGED"
  | "IN_PROGRESS"
  | "PENDING_ACCEPTANCE"
  | "CLOSED"
  | "REJECTED";

export interface Defect {
  id: number;
  projectId: number;
  versionId: number | null;
  title: string;
  description: string;
  severity: string;
  status: DefectStatus;
  statusLabel: string | null;
  reporterId: number;
  assigneeId: number | null;
  moduleName: string | null;
  aiSuggestion: string | null;
  triageNote: string | null;
  createdAt: string;
  updatedAt: string;
  closedAt: string | null;
}

export interface CreateDefectBody {
  title: string;
  description: string;
  reporterId: number;
  severity?: string;
  moduleName?: string;
  assigneeId?: number;
}

export interface RoomBinding {
  id: number | null;
  roomId: string;
  scopeType: string;
  projectId: number | null;
  defectId: number | null;
  goalTitle: string | null;
  ownerUserId: number;
  createdAt: string | null;
}

export interface GroupMessage {
  id: string;
  ts: number;
  from: string;
  to: string[];
  text: string;
  kind: "human" | "agent";
  round: number | null;
  late?: boolean;
  retracted?: boolean;
  images?: Array<{ name: string; mimeType: string; data: string }>;
}

export interface RoomSnapshot {
  id: string;
  name: string;
  pendingQuestion: string | null;
  memberStatuses?: Record<string, { kind: string; detail: string }>;
  messages: GroupMessage[];
}

export function listDefects(projectId: number, status?: string): Promise<Defect[]> {
  const query = status ? `?status=${encodeURIComponent(status)}` : "";
  return request<Defect[]>(`/api/projects/${projectId}/defects${query}`);
}

export function createDefect(projectId: number, body: CreateDefectBody): Promise<Defect> {
  return request<Defect>(`/api/projects/${projectId}/defects`, {
    method: "POST",
    body: JSON.stringify(body),
  });
}

export function saveSuggestion(id: number, aiSuggestion: string): Promise<Defect> {
  return request<Defect>(`/api/defects/${id}/suggestion`, {
    method: "POST",
    body: JSON.stringify({ aiSuggestion }),
  });
}

/** 从缺陷协同房间的 Agent 回复同步预分诊建议（只写建议不改状态）。 */
export function syncSuggestion(id: number): Promise<Defect> {
  return request<Defect>(`/api/defects/${id}/suggestion/sync`, { method: "POST" });
}

export function triageDefect(
  id: number,
  body: { severity?: string; moduleName?: string; assigneeId?: number; triageNote?: string },
): Promise<Defect> {
  return request<Defect>(`/api/defects/${id}/triage`, {
    method: "POST",
    body: JSON.stringify(body),
  });
}

export function transitionDefect(
  id: number,
  action: "start" | "submit-acceptance" | "accept" | "reject" | "rework",
  body?: Record<string, unknown>,
): Promise<Defect> {
  return request<Defect>(`/api/defects/${id}/${action}`, {
    method: "POST",
    body: JSON.stringify(body ?? {}),
  });
}

export function bindDefectRoom(defectId: number): Promise<RoomBinding> {
  return request<RoomBinding>(`/api/defects/${defectId}/room`, { method: "POST" });
}

export function getDefectRoom(defectId: number): Promise<RoomBinding> {
  return request<RoomBinding>(`/api/defects/${defectId}/room`);
}

export function getRoom(roomId: string): Promise<RoomSnapshot> {
  return request<RoomSnapshot>(`/api/rooms/${encodeURIComponent(roomId)}`);
}

export function sendRoomMessage(roomId: string, text: string): Promise<{ echo: string | null; roomId: string }> {
  return request<{ echo: string | null; roomId: string }>(
    `/api/rooms/${encodeURIComponent(roomId)}/messages`,
    { method: "POST", body: JSON.stringify({ text }) },
  );
}

export function retractRoomMessage(roomId: string, id: string): Promise<void> {
  return request<void>(`/api/rooms/${encodeURIComponent(roomId)}/retract`, {
    method: "POST",
    body: JSON.stringify({ id }),
  });
}

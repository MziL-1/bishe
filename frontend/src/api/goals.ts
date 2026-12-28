import { request } from "./http";

export interface PersonalGoal {
  roomId: string;
  goalTitle: string;
  ownerUserId: number | null;
  createdAt: string | null;
  taskTotal: number;
  taskDone: number;
}

export interface Subtask {
  id: number;
  roomId: string;
  goalTitle: string;
  title: string;
  status: "TODO" | "DOING" | "DONE";
  assigneeAgent: string | null;
  sortNo: number | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface GoalDetail {
  goal: PersonalGoal;
  tasks: Subtask[];
  snapshot: {
    id: string;
    name: string;
    pendingQuestion: string | null;
    memberStatuses?: Record<string, { kind: string; detail: string }>;
    messages: Array<{
      id: string;
      ts: number;
      from: string;
      text: string;
      kind: "human" | "agent";
      round: number | null;
      late?: boolean;
      retracted?: boolean;
    }>;
  };
}

export function listGoals(): Promise<PersonalGoal[]> {
  return request<PersonalGoal[]>("/api/goals");
}

export function createGoal(title: string): Promise<PersonalGoal> {
  return request<PersonalGoal>("/api/goals", {
    method: "POST",
    body: JSON.stringify({ title }),
  });
}

export function getGoal(roomId: string): Promise<GoalDetail> {
  return request<GoalDetail>(`/api/goals/${encodeURIComponent(roomId)}`);
}

export function addSubtask(
  roomId: string,
  body: { title: string; assigneeAgent?: string; sortNo?: number },
): Promise<Subtask> {
  return request<Subtask>(`/api/goals/${encodeURIComponent(roomId)}/tasks`, {
    method: "POST",
    body: JSON.stringify(body),
  });
}

export function updateSubtask(
  roomId: string,
  taskId: number,
  body: { title?: string; status?: string; assigneeAgent?: string; sortNo?: number },
): Promise<Subtask> {
  return request<Subtask>(
    `/api/goals/${encodeURIComponent(roomId)}/tasks/${taskId}`,
    { method: "PATCH", body: JSON.stringify(body) },
  );
}

export function deleteSubtask(roomId: string, taskId: number): Promise<void> {
  return request<void>(`/api/goals/${encodeURIComponent(roomId)}/tasks/${taskId}`, {
    method: "DELETE",
  });
}

export function startGoalTask(roomId: string): Promise<{ echo: string | null }> {
  return request<{ echo: string | null }>(
    `/api/goals/${encodeURIComponent(roomId)}/start-task`,
    { method: "POST" },
  );
}

export function stopGoalTask(roomId: string): Promise<{ echo: string | null }> {
  return request<{ echo: string | null }>(
    `/api/goals/${encodeURIComponent(roomId)}/stop-task`,
    { method: "POST" },
  );
}

export function sendGoalMessage(
  roomId: string,
  text: string,
): Promise<{ echo: string | null; roomId: string }> {
  return request<{ echo: string | null; roomId: string }>(
    `/api/goals/${encodeURIComponent(roomId)}/messages`,
    { method: "POST", body: JSON.stringify({ text }) },
  );
}

export function exportGoal(roomId: string): Promise<Record<string, unknown>> {
  return request<Record<string, unknown>>(
    `/api/goals/${encodeURIComponent(roomId)}/export`,
  );
}

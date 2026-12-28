import { request } from "./http";

export interface Project {
  id: number;
  name: string;
  description: string | null;
  repoUrl: string | null;
  techStack: string | null;
  ownerId: number;
  status: string;
  createdAt: string;
  updatedAt: string;
}

export interface Version {
  id: number;
  projectId: number;
  name: string;
  status: string;
  createdAt: string;
}

export interface Knowledge {
  id: number;
  projectId: number;
  kind: string;
  title: string;
  content: string;
  moduleName: string | null;
  ownerName: string | null;
  updatedBy: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface ProjectionResult {
  roomId: string;
  notes: number;
}

export type KnowledgeKind =
  | "MODULE"
  | "OWNER"
  | "CONVENTION"
  | "DEFECT_HISTORY"
  | "DOC";

export const KNOWLEDGE_KINDS: KnowledgeKind[] = [
  "MODULE",
  "OWNER",
  "CONVENTION",
  "DEFECT_HISTORY",
  "DOC",
];

export function listProjects(): Promise<Project[]> {
  return request<Project[]>("/api/projects");
}

export function createProject(body: {
  name: string;
  description?: string;
  repoUrl?: string;
  techStack?: string;
}): Promise<Project> {
  return request<Project>("/api/projects", {
    method: "POST",
    body: JSON.stringify(body),
  });
}

export function updateProject(
  id: number,
  body: {
    name?: string;
    description?: string;
    repoUrl?: string;
    techStack?: string;
    status?: string;
  },
): Promise<Project> {
  return request<Project>(`/api/projects/${id}`, {
    method: "PATCH",
    body: JSON.stringify(body),
  });
}

export function deleteProject(id: number): Promise<void> {
  return request<void>(`/api/projects/${id}`, { method: "DELETE" });
}

export function listVersions(projectId: number): Promise<Version[]> {
  return request<Version[]>(`/api/projects/${projectId}/versions`);
}

export function createVersion(
  projectId: number,
  body: { name: string; status?: string },
): Promise<Version> {
  return request<Version>(`/api/projects/${projectId}/versions`, {
    method: "POST",
    body: JSON.stringify(body),
  });
}

export function deleteVersion(id: number): Promise<void> {
  return request<void>(`/api/versions/${id}`, { method: "DELETE" });
}

export function listKnowledge(projectId: number): Promise<Knowledge[]> {
  return request<Knowledge[]>(`/api/projects/${projectId}/knowledge`);
}

export function createKnowledge(
  projectId: number,
  body: {
    kind: KnowledgeKind;
    title: string;
    content: string;
    moduleName?: string;
    ownerName?: string;
  },
): Promise<Knowledge> {
  return request<Knowledge>(`/api/projects/${projectId}/knowledge`, {
    method: "POST",
    body: JSON.stringify(body),
  });
}

export function deleteKnowledge(id: number): Promise<void> {
  return request<void>(`/api/knowledge/${id}`, { method: "DELETE" });
}

export function projectKnowledge(projectId: number): Promise<ProjectionResult> {
  return request<ProjectionResult>(
    `/api/projects/${projectId}/knowledge/projection`,
    { method: "POST" },
  );
}

export function roomMemory(
  projectId: number,
): Promise<Array<{ id: string; ts: number; from: string; text: string }>> {
  return request(`/api/projects/${projectId}/knowledge/projection`);
}

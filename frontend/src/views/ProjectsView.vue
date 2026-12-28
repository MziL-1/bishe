<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import {
  KNOWLEDGE_KINDS,
  createKnowledge,
  createProject,
  createVersion,
  deleteKnowledge,
  deleteProject,
  deleteVersion,
  listKnowledge,
  listProjects,
  listVersions,
  projectKnowledge,
  roomMemory,
  type Knowledge,
  type KnowledgeKind,
  type Project,
  type Version,
} from "../api/projects";

const projects = ref<Project[]>([]);
const selectedId = ref<number | null>(null);
const versions = ref<Version[]>([]);
const knowledge = ref<Knowledge[]>([]);
const memory = ref<Array<{ id: string; from: string; text: string }>>([]);
const projection = ref<string | null>(null);
const error = ref<string | null>(null);
const notice = ref<string | null>(null);

const newProject = ref({ name: "", description: "", repoUrl: "", techStack: "" });
const newVersion = ref({ name: "", status: "PLANNED" });
const newKnowledge = ref({
  kind: "MODULE" as KnowledgeKind,
  title: "",
  content: "",
  moduleName: "",
  ownerName: "",
});

const selected = computed(
  () => projects.value.find((p) => p.id === selectedId.value) ?? null,
);

function fail(e: unknown): void {
  error.value = e instanceof Error ? e.message : String(e);
  notice.value = null;
}

function flash(text: string): void {
  notice.value = text;
  error.value = null;
}

async function loadProjects(): Promise<void> {
  try {
    projects.value = await listProjects();
    if (selectedId.value === null && projects.value.length > 0) {
      await select(projects.value[0]!.id);
    }
  } catch (e) {
    fail(e);
  }
}

async function select(id: number): Promise<void> {
  selectedId.value = id;
  projection.value = null;
  memory.value = [];
  try {
    const [v, k] = await Promise.all([listVersions(id), listKnowledge(id)]);
    versions.value = v;
    knowledge.value = k;
    error.value = null;
  } catch (e) {
    fail(e);
  }
}

async function addProject(): Promise<void> {
  if (!newProject.value.name.trim()) {
    error.value = "项目名不能为空";
    return;
  }
  try {
    const created = await createProject({
      name: newProject.value.name.trim(),
      description: newProject.value.description.trim() || undefined,
      repoUrl: newProject.value.repoUrl.trim() || undefined,
      techStack: newProject.value.techStack.trim() || undefined,
    });
    newProject.value = { name: "", description: "", repoUrl: "", techStack: "" };
    await loadProjects();
    await select(created.id);
    flash(`已创建项目「${created.name}」`);
  } catch (e) {
    fail(e);
  }
}

async function removeProject(): Promise<void> {
  if (selectedId.value === null) return;
  try {
    await deleteProject(selectedId.value);
    selectedId.value = null;
    versions.value = [];
    knowledge.value = [];
    await loadProjects();
    flash("项目已删除");
  } catch (e) {
    fail(e);
  }
}

async function addVersion(): Promise<void> {
  if (selectedId.value === null || !newVersion.value.name.trim()) {
    error.value = "版本名不能为空";
    return;
  }
  try {
    await createVersion(selectedId.value, {
      name: newVersion.value.name.trim(),
      status: newVersion.value.status,
    });
    newVersion.value = { name: "", status: "PLANNED" };
    versions.value = await listVersions(selectedId.value);
    flash("版本已添加");
  } catch (e) {
    fail(e);
  }
}

async function removeVersion(id: number): Promise<void> {
  if (selectedId.value === null) return;
  try {
    await deleteVersion(id);
    versions.value = await listVersions(selectedId.value);
    flash("版本已删除");
  } catch (e) {
    fail(e);
  }
}

async function addKnowledge(): Promise<void> {
  if (selectedId.value === null) return;
  if (!newKnowledge.value.title.trim() || !newKnowledge.value.content.trim()) {
    error.value = "标题和内容不能为空";
    return;
  }
  try {
    await createKnowledge(selectedId.value, {
      kind: newKnowledge.value.kind,
      title: newKnowledge.value.title.trim(),
      content: newKnowledge.value.content.trim(),
      moduleName: newKnowledge.value.moduleName.trim() || undefined,
      ownerName: newKnowledge.value.ownerName.trim() || undefined,
    });
    newKnowledge.value = {
      kind: "MODULE",
      title: "",
      content: "",
      moduleName: "",
      ownerName: "",
    };
    knowledge.value = await listKnowledge(selectedId.value);
    flash("知识条目已保存（点「投影到共享记忆」同步给 Agent）");
  } catch (e) {
    fail(e);
  }
}

async function removeKnowledge(id: number): Promise<void> {
  if (selectedId.value === null) return;
  try {
    await deleteKnowledge(id);
    knowledge.value = await listKnowledge(selectedId.value);
    flash("知识条目已删除");
  } catch (e) {
    fail(e);
  }
}

async function projectToMemory(): Promise<void> {
  if (selectedId.value === null) return;
  try {
    const result = await projectKnowledge(selectedId.value);
    projection.value = `已投影 ${result.notes} 条到 ${result.roomId}`;
    memory.value = await roomMemory(selectedId.value);
    flash(projection.value);
  } catch (e) {
    fail(e);
  }
}

onMounted(loadProjects);
</script>

<template>
  <section class="projects">
    <h1>项目建档与知识库</h1>
    <p v-if="error" class="error">{{ error }}</p>
    <p v-else-if="notice" class="notice">{{ notice }}</p>

    <div class="projects__grid">
      <div class="card">
        <h2>项目列表</h2>
        <ul class="list">
          <li v-for="p in projects" :key="p.id">
            <button
              type="button"
              :class="{ active: p.id === selectedId }"
              @click="select(p.id)"
            >
              #{{ p.id }} {{ p.name }} · {{ p.status }}
            </button>
          </li>
        </ul>
        <p v-if="projects.length === 0">还没有项目，先在下面建一个。</p>

        <h3>新建项目</h3>
        <form class="form" @submit.prevent="addProject">
          <input v-model="newProject.name" placeholder="项目名" required />
          <input v-model="newProject.description" placeholder="项目描述" />
          <input v-model="newProject.repoUrl" placeholder="仓库地址（可选）" />
          <input v-model="newProject.techStack" placeholder="技术栈（可选）" />
          <button type="submit">创建项目</button>
        </form>
        <button
          v-if="selected"
          type="button"
          class="danger"
          @click="removeProject"
        >
          删除当前项目
        </button>
      </div>

      <div v-if="selected" class="card">
        <h2>#{{ selected.id }} {{ selected.name }}</h2>
        <p class="meta">
          技术栈：{{ selected.techStack || "未填写" }} · 仓库：{{
            selected.repoUrl || "未填写"
          }}
        </p>

        <h3>版本 / 里程碑</h3>
        <ul class="list">
          <li v-for="v in versions" :key="v.id">
            {{ v.name }} · {{ v.status }}
            <button type="button" class="link" @click="removeVersion(v.id)">
              删除
            </button>
          </li>
        </ul>
        <form class="form form--row" @submit.prevent="addVersion">
          <input v-model="newVersion.name" placeholder="版本名，如 v1.2" />
          <select v-model="newVersion.status">
            <option value="PLANNED">PLANNED</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="RELEASED">RELEASED</option>
          </select>
          <button type="submit">添加版本</button>
        </form>

        <h3>项目知识库（Agent 预分诊依据）</h3>
        <ul class="list">
          <li v-for="k in knowledge" :key="k.id">
            <strong>[{{ k.kind }}] {{ k.title }}</strong>：{{ k.content }}
            <span v-if="k.moduleName">（模块：{{ k.moduleName }}）</span>
            <span v-if="k.ownerName">（负责人：{{ k.ownerName }}）</span>
            <button type="button" class="link" @click="removeKnowledge(k.id)">
              删除
            </button>
          </li>
        </ul>
        <form class="form" @submit.prevent="addKnowledge">
          <select v-model="newKnowledge.kind">
            <option v-for="kind in KNOWLEDGE_KINDS" :key="kind" :value="kind">
              {{ kind }}
            </option>
          </select>
          <input v-model="newKnowledge.title" placeholder="标题" required />
          <textarea
            v-model="newKnowledge.content"
            placeholder="内容（模块职责 / 负责人 / 约定 / 历史缺陷）"
            required
          />
          <div class="form--row">
            <input v-model="newKnowledge.moduleName" placeholder="模块名（可选）" />
            <input v-model="newKnowledge.ownerName" placeholder="负责人（可选）" />
          </div>
          <button type="submit">保存知识条目</button>
        </form>

        <div class="projection">
          <button type="button" @click="projectToMemory">
            投影到房间共享记忆
          </button>
          <span v-if="projection">{{ projection }}</span>
        </div>
        <div v-if="memory.length > 0" class="memory">
          <h4>房间当前记忆（proj-{{ selected.id }}）</h4>
          <p v-for="note in memory" :key="note.id">
            {{ note.text }} —— {{ note.from }}
          </p>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.projects__grid {
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: 16px;
}
.form {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 8px 0;
}
.form--row {
  flex-direction: row;
  align-items: center;
}
.form input,
.form select,
.form textarea {
  padding: 6px 8px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
}
.form button,
.projection button {
  padding: 7px 12px;
  border: 0;
  border-radius: 6px;
  background: #2563eb;
  color: #fff;
  cursor: pointer;
}
.list {
  list-style: none;
  margin: 8px 0;
  padding: 0;
}
.list li {
  padding: 6px 0;
  border-bottom: 1px solid #f3f4f6;
  font-size: 13px;
}
.list button.active {
  font-weight: bold;
  color: #2563eb;
}
.link {
  border: 0;
  background: transparent;
  color: #b91c1c;
  cursor: pointer;
}
.danger {
  border: 0;
  background: #fee2e2;
  color: #b91c1c;
  border-radius: 6px;
  padding: 6px 10px;
  cursor: pointer;
}
.meta {
  color: #6b7280;
  font-size: 13px;
}
.projection {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 12px;
}
.notice {
  color: #15803d;
}
</style>

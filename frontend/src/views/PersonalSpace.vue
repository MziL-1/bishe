<script setup lang="ts">
import { onMounted, onUnmounted, ref } from "vue";
import { getToken } from "../api/http";
import {
  addSubtask,
  createGoal,
  deleteSubtask,
  exportGoal,
  getGoal,
  listGoals,
  sendGoalMessage,
  startGoalTask,
  stopGoalTask,
  updateSubtask,
  type GoalDetail,
  type PersonalGoal,
  type Subtask,
} from "../api/goals";

const goals = ref<PersonalGoal[]>([]);
const detail = ref<GoalDetail | null>(null);
const newGoalTitle = ref("");
const newTaskTitle = ref("");
const newTaskAgent = ref("");
const messageText = ref("");
const error = ref<string | null>(null);
const notice = ref<string | null>(null);

let source: EventSource | null = null;

type ChatMessage = GoalDetail["snapshot"]["messages"][number];

function fail(e: unknown): void {
  error.value = e instanceof Error ? e.message : String(e);
  notice.value = null;
}

function flash(text: string): void {
  notice.value = text;
  error.value = null;
}

async function loadGoals(): Promise<void> {
  try {
    goals.value = await listGoals();
    error.value = null;
  } catch (e) {
    fail(e);
  }
}

async function submitGoal(): Promise<void> {
  if (!newGoalTitle.value.trim()) {
    error.value = "目标标题不能为空";
    return;
  }
  try {
    const created = await createGoal(newGoalTitle.value.trim());
    newGoalTitle.value = "";
    flash(`已创建个人目标与房间 ${created.roomId}`);
    await loadGoals();
    await openGoal(created.roomId);
  } catch (e) {
    fail(e);
  }
}

function connectEvents(roomId: string): void {
  source?.close();
  const token = getToken();
  source = new EventSource(
    token ? `/api/events?token=${encodeURIComponent(token)}` : "/api/events",
  );
  source.onmessage = (event) => {
    if (!detail.value || detail.value.goal.roomId !== roomId) return;
    try {
      const payload = JSON.parse(event.data) as {
        type: string;
        roomId?: string;
        rows?: ChatMessage[];
        id?: string;
        statuses?: Record<string, { kind: string; detail: string }>;
        notices?: Array<{ text: string }>;
      };
      if (payload.roomId !== roomId) return;
      const snapshot = detail.value.snapshot;
      if (payload.type === "rows" && payload.rows) {
        const have = new Set(snapshot.messages.map((m) => m.id));
        const added = payload.rows.filter((m) => !have.has(m.id));
        if (added.length > 0) {
          snapshot.messages = [...snapshot.messages, ...added];
        }
      } else if (payload.type === "retract" && payload.id) {
        snapshot.messages = snapshot.messages.map((m) =>
          m.id === payload.id ? { ...m, retracted: true } : m,
        );
      } else if (payload.type === "status" && payload.statuses) {
        snapshot.memberStatuses = payload.statuses;
      } else if (payload.type === "notice" && payload.notices) {
        for (const n of payload.notices) {
          snapshot.messages = [
            ...snapshot.messages,
            {
              id: `notice-${Date.now()}-${Math.random()}`,
              ts: Date.now(),
              from: "system",
              text: n.text,
              kind: "agent",
              round: null,
            },
          ];
        }
      }
    } catch {
      /* ignore malformed frame */
    }
  };
}

async function openGoal(roomId: string): Promise<void> {
  try {
    detail.value = await getGoal(roomId);
    connectEvents(roomId);
    error.value = null;
  } catch (e) {
    fail(e);
  }
}

async function submitTask(): Promise<void> {
  if (!detail.value || !newTaskTitle.value.trim()) return;
  try {
    await addSubtask(detail.value.goal.roomId, {
      title: newTaskTitle.value.trim(),
      assigneeAgent: newTaskAgent.value.trim() || undefined,
    });
    newTaskTitle.value = "";
    newTaskAgent.value = "";
    await openGoal(detail.value.goal.roomId);
    flash("已添加子任务");
  } catch (e) {
    fail(e);
  }
}

async function cycleStatus(task: Subtask): Promise<void> {
  if (!detail.value) return;
  const next = task.status === "TODO" ? "DOING" : task.status === "DOING" ? "DONE" : "TODO";
  try {
    await updateSubtask(detail.value.goal.roomId, task.id, { status: next });
    await openGoal(detail.value.goal.roomId);
  } catch (e) {
    fail(e);
  }
}

async function removeTask(task: Subtask): Promise<void> {
  if (!detail.value) return;
  try {
    await deleteSubtask(detail.value.goal.roomId, task.id);
    await openGoal(detail.value.goal.roomId);
  } catch (e) {
    fail(e);
  }
}

async function startTask(): Promise<void> {
  if (!detail.value) return;
  try {
    const result = await startGoalTask(detail.value.goal.roomId);
    flash(result.echo ?? "已下发 /task");
  } catch (e) {
    fail(e);
  }
}

async function stopTask(): Promise<void> {
  if (!detail.value) return;
  try {
    const result = await stopGoalTask(detail.value.goal.roomId);
    flash(result.echo ?? "已停止 /task");
  } catch (e) {
    fail(e);
  }
}

async function sendMessage(): Promise<void> {
  if (!detail.value || !messageText.value.trim()) return;
  try {
    await sendGoalMessage(detail.value.goal.roomId, messageText.value.trim());
    messageText.value = "";
  } catch (e) {
    fail(e);
  }
}

async function retractMessage(id: string): Promise<void> {
  if (!detail.value) return;
  try {
    await fetch(
      `/api/rooms/${encodeURIComponent(detail.value.goal.roomId)}/retract`,
      {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify({ id }),
      },
    );
    detail.value.snapshot.messages = detail.value.snapshot.messages.map((m) =>
      m.id === id ? { ...m, retracted: true } : m,
    );
  } catch (e) {
    fail(e);
  }
}

async function downloadExport(): Promise<void> {
  if (!detail.value) return;
  try {
    const data = await exportGoal(detail.value.goal.roomId);
    const blob = new Blob([JSON.stringify(data, null, 2)], {
      type: "application/json;charset=utf-8",
    });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `${detail.value.goal.roomId}.json`;
    link.click();
    URL.revokeObjectURL(url);
    flash("已导出目标汇总");
  } catch (e) {
    fail(e);
  }
}

onMounted(() => {
  void loadGoals();
});

onUnmounted(() => {
  source?.close();
});
</script>

<template>
  <section class="board">
    <div class="toolbar">
      <button type="button" @click="loadGoals">刷新目标</button>
      <span v-if="notice" class="status status--ok">{{ notice }}</span>
      <span v-if="error" class="status status--err">{{ error }}</span>
    </div>

    <div class="card">
      <h3>新建个人目标</h3>
      <div class="form-grid">
        <input
          v-model="newGoalTitle"
          placeholder="例如：整理本学期毕设开题材料"
          @keyup.enter="submitGoal"
        />
        <button type="button" @click="submitGoal">创建目标与房间</button>
      </div>
      <table class="table">
        <thead>
          <tr><th>目标</th><th>房间</th><th>子任务</th><th>操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="g in goals" :key="g.roomId">
            <td><strong>{{ g.goalTitle }}</strong></td>
            <td><code>{{ g.roomId }}</code></td>
            <td>{{ g.taskDone }}/{{ g.taskTotal }}</td>
            <td><button type="button" class="ghost" @click="openGoal(g.roomId)">打开</button></td>
          </tr>
          <tr v-if="goals.length === 0">
            <td colspan="4" class="dim">还没有个人目标</td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="detail" class="card">
      <div class="toolbar">
        <h3>{{ detail.goal.goalTitle }}</h3>
        <button type="button" @click="startTask">/task 启动接力</button>
        <button type="button" class="ghost" @click="stopTask">停止</button>
        <button type="button" class="ghost" @click="downloadExport">汇总导出</button>
      </div>

      <div class="statuses">
        <span v-for="(st, name) in detail.snapshot.memberStatuses" :key="name" class="badge">
          {{ name }} · {{ st.kind }} · {{ st.detail }}
        </span>
      </div>

      <h4>子任务</h4>
      <div class="form-grid">
        <input v-model="newTaskTitle" placeholder="子任务标题" @keyup.enter="submitTask" />
        <input v-model="newTaskAgent" placeholder="指派 Agent（可空）" />
        <button type="button" @click="submitTask">添加</button>
      </div>
      <table class="table">
        <thead><tr><th>标题</th><th>Agent</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="t in detail.tasks" :key="t.id">
            <td>{{ t.title }}</td>
            <td>{{ t.assigneeAgent ?? "未指定" }}</td>
            <td><span class="badge">{{ t.status }}</span></td>
            <td class="actions">
              <button type="button" class="ghost" @click="cycleStatus(t)">切换状态</button>
              <button type="button" class="ghost" @click="removeTask(t)">删除</button>
            </td>
          </tr>
          <tr v-if="detail.tasks.length === 0">
            <td colspan="4" class="dim">还没有子任务</td>
          </tr>
        </tbody>
      </table>

      <h4>协同消息（@定向 / 问答 / 撤回）</h4>
      <div class="messages">
        <div
          v-for="m in detail.snapshot.messages"
          :key="m.id"
          class="message"
          :class="{ 'message--human': m.kind === 'human' }"
        >
          <div class="message__head">
            <strong>{{ m.from }}</strong>
            <span v-if="m.round !== null" class="dim">R{{ m.round }}</span>
            <span v-if="m.late" class="badge">迟到</span>
            <button
              v-if="m.kind === 'human' && !m.retracted"
              type="button"
              class="ghost"
              @click="retractMessage(m.id)"
            >
              撤回
            </button>
          </div>
          <div class="message__body">
            <span v-if="m.retracted" class="dim">已撤回</span>
            <template v-else>{{ m.text }}</template>
          </div>
        </div>
        <div v-if="detail.snapshot.messages.length === 0" class="dim">还没有消息</div>
      </div>
      <div class="composer">
        <input
          v-model="messageText"
          placeholder="在目标房间里说点什么（@成员 定向）"
          @keyup.enter="sendMessage"
        />
        <button type="button" @click="sendMessage">发送</button>
      </div>
    </div>
  </section>
</template>

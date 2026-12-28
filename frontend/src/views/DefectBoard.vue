<script setup lang="ts">
import { onMounted, onUnmounted, ref } from "vue";
import {
  bindDefectRoom,
  createDefect,
  getDefectRoom,
  getRoom,
  listDefects,
  retractRoomMessage,
  sendRoomMessage,
  syncSuggestion,
  transitionDefect,
  triageDefect,
  type Defect,
  type DefectStatus,
  type GroupMessage,
  type RoomBinding,
} from "../api/defects";
import { getToken } from "../api/http";

const SEVERITIES = ["BLOCKER", "CRITICAL", "MAJOR", "MINOR", "TRIVIAL"];

const projectId = ref(1);
const defects = ref<Defect[]>([]);
const error = ref<string | null>(null);
const notice = ref<string | null>(null);
const loading = ref(false);

const newTitle = ref("");
const newDescription = ref("");
const newSeverity = ref("MAJOR");
const newModule = ref("");
const reporterId = ref(1);

const triagingId = ref<number | null>(null);
const triageAssignee = ref(1);
const triageModule = ref("");
const triageNote = ref("");

const activeDefect = ref<Defect | null>(null);
const roomBinding = ref<RoomBinding | null>(null);
const messages = ref<GroupMessage[]>([]);
const messageText = ref("");
const statuses = ref<Record<string, { kind: string; detail: string }>>({});

let source: EventSource | null = null;

function fail(e: unknown): void {
  error.value = e instanceof Error ? e.message : String(e);
  notice.value = null;
}

function flash(text: string): void {
  notice.value = text;
  error.value = null;
}

async function loadDefects(): Promise<void> {
  loading.value = true;
  try {
    defects.value = await listDefects(projectId.value);
    error.value = null;
  } catch (e) {
    fail(e);
  } finally {
    loading.value = false;
  }
}

async function submitDefect(): Promise<void> {
  if (!newTitle.value.trim() || !newDescription.value.trim()) {
    error.value = "标题和描述不能为空";
    return;
  }
  try {
    const created = await createDefect(projectId.value, {
      title: newTitle.value.trim(),
      description: newDescription.value.trim(),
      reporterId: reporterId.value,
      severity: newSeverity.value,
      moduleName: newModule.value.trim() || undefined,
    });
    newTitle.value = "";
    newDescription.value = "";
    newModule.value = "";
    flash(`已创建缺陷 #${created.id}（待分诊）`);
    await loadDefects();
  } catch (e) {
    fail(e);
  }
}

function startTriage(defect: Defect): void {
  triagingId.value = defect.id;
  triageAssignee.value = defect.assigneeId ?? 1;
  triageModule.value = defect.moduleName ?? "";
  triageNote.value = "";
}

async function confirmTriage(defect: Defect): Promise<void> {
  try {
    await triageDefect(defect.id, {
      assigneeId: triageAssignee.value,
      moduleName: triageModule.value.trim() || undefined,
      triageNote: triageNote.value.trim() || undefined,
    });
    triagingId.value = null;
    flash(`缺陷 #${defect.id} 已分诊`);
    await loadDefects();
  } catch (e) {
    fail(e);
  }
}

async function pullSuggestion(defect: Defect): Promise<void> {
  try {
    await syncSuggestion(defect.id);
    flash(`已同步缺陷 #${defect.id} 的 Agent 预分诊建议`);
    await loadDefects();
  } catch (e) {
    fail(e);
  }
}

async function move(defect: Defect, action: "start" | "submit-acceptance" | "accept" | "reject" | "rework"): Promise<void> {
  try {
    if (action === "reject") {
      const reason = window.prompt("驳回原因（可空）") ?? "";
      await transitionDefect(defect.id, action, { note: reason });
    } else {
      await transitionDefect(defect.id, action);
    }
    flash(`缺陷 #${defect.id} 状态已更新`);
    await loadDefects();
  } catch (e) {
    fail(e);
  }
}

async function openRoom(defect: Defect): Promise<void> {
  try {
    activeDefect.value = defect;
    let binding: RoomBinding;
    try {
      binding = await getDefectRoom(defect.id);
    } catch {
      binding = await bindDefectRoom(defect.id);
    }
    roomBinding.value = binding;
    const snapshot = await getRoom(binding.roomId);
    messages.value = snapshot.messages;
    statuses.value = snapshot.memberStatuses ?? {};
    flash(`已打开协同房间 ${binding.roomId}`);
  } catch (e) {
    fail(e);
  }
}

async function sendMessage(): Promise<void> {
  const binding = roomBinding.value;
  if (!binding || !messageText.value.trim()) return;
  try {
    const result = await sendRoomMessage(binding.roomId, messageText.value.trim());
    if (result.echo) {
      messages.value = [
        ...messages.value,
        { id: `echo-${Date.now()}`, ts: Date.now(), from: "system", to: [], text: result.echo, kind: "human", round: null },
      ];
    }
    messageText.value = "";
  } catch (e) {
    fail(e);
  }
}

async function retract(id: string): Promise<void> {
  const binding = roomBinding.value;
  if (!binding) return;
  try {
    await retractRoomMessage(binding.roomId, id);
    messages.value = messages.value.map((m) => (m.id === id ? { ...m, retracted: true } : m));
  } catch (e) {
    fail(e);
  }
}

function connectEvents(): void {
  source = new EventSource("/api/events?token=" + encodeURIComponent(getToken() ?? ""));
  source.onmessage = (event) => {
    try {
      const payload = JSON.parse(event.data) as {
        type: string;
        roomId?: string;
        rows?: GroupMessage[];
        id?: string;
        notices?: Array<{ level: string; text: string }>;
        statuses?: Record<string, { kind: string; detail: string }>;
      };
      const roomId = roomBinding.value?.roomId;
      if (!roomId || payload.roomId !== roomId) return;
      if (payload.type === "rows" && payload.rows) {
        const have = new Set(messages.value.map((m) => m.id));
        const added = payload.rows.filter((m) => !have.has(m.id));
        if (added.length > 0) messages.value = [...messages.value, ...added];
      } else if (payload.type === "retract" && payload.id) {
        messages.value = messages.value.map((m) =>
          m.id === payload.id ? { ...m, retracted: true } : m,
        );
      } else if (payload.type === "status" && payload.statuses) {
        statuses.value = payload.statuses;
      } else if (payload.type === "notice" && payload.notices) {
        for (const n of payload.notices) {
          messages.value = [
            ...messages.value,
            { id: `notice-${Date.now()}-${Math.random()}`, ts: Date.now(), from: "system", to: [], text: n.text, kind: "agent", round: null },
          ];
        }
      }
    } catch {
      /* ignore malformed frame */
    }
  };
  source.onerror = () => {
    /* EventSource reconnects by itself */
  };
}

function statusActions(status: DefectStatus): string[] {
  switch (status) {
    case "PENDING_TRIAGE":
      return ["triage"];
    case "TRIAGED":
      return ["start"];
    case "IN_PROGRESS":
      return ["submit-acceptance"];
    case "PENDING_ACCEPTANCE":
      return ["accept", "reject"];
    case "REJECTED":
      return ["rework"];
    default:
      return [];
  }
}

const ACTION_LABELS: Record<string, string> = {
  triage: "一键分诊",
  start: "开始处理",
  "submit-acceptance": "提交验收",
  accept: "验收通过",
  reject: "打回",
  rework: "重新处理",
};

onMounted(() => {
  void loadDefects();
  connectEvents();
});

onUnmounted(() => {
  source?.close();
});
</script>

<template>
  <section class="board">
    <div class="toolbar">
      <label>项目 ID <input v-model.number="projectId" type="number" min="1" /></label>
      <button type="button" @click="loadDefects">刷新缺陷</button>
      <span v-if="loading" class="status">加载中…</span>
      <span v-if="notice" class="status status--ok">{{ notice }}</span>
      <span v-if="error" class="status status--err">{{ error }}</span>
    </div>

    <div class="card">
      <h3>提缺陷（测试/负责人）</h3>
      <div class="form-grid">
        <input v-model="newTitle" placeholder="标题" />
        <select v-model="newSeverity">
          <option v-for="s in SEVERITIES" :key="s" :value="s">{{ s }}</option>
        </select>
        <input v-model="newModule" placeholder="模块（可空）" />
        <input v-model.number="reporterId" type="number" min="1" placeholder="提交人 ID" />
      </div>
      <textarea v-model="newDescription" rows="2" placeholder="现象描述（真实场景可附图）"></textarea>
      <button type="button" @click="submitDefect">提交缺陷</button>
    </div>

    <div class="card">
      <h3>缺陷列表</h3>
      <table class="table">
        <thead>
          <tr>
            <th>#</th>
            <th>标题</th>
            <th>严重度</th>
            <th>状态</th>
            <th>处理人</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="d in defects" :key="d.id">
            <td>{{ d.id }}</td>
            <td>
              <strong>{{ d.title }}</strong>
              <div class="dim">{{ d.description }}</div>
              <details v-if="d.aiSuggestion" class="suggestion">
                <summary>Agent 预分诊建议</summary>
                <div class="dim">{{ d.aiSuggestion }}</div>
              </details>
            </td>
            <td>{{ d.severity }}</td>
            <td><span class="badge">{{ d.statusLabel ?? d.status }}</span></td>
            <td>{{ d.assigneeId ?? "未指派" }}</td>
            <td class="actions">
              <template v-for="action in statusActions(d.status)" :key="action">
                <button
                  v-if="action === 'triage'"
                  type="button"
                  @click="startTriage(d)"
                >
                  {{ ACTION_LABELS[action] }}
                </button>
                <button
                  v-else
                  type="button"
                  @click="move(d, action as 'start' | 'submit-acceptance' | 'accept' | 'reject' | 'rework')"
                >
                  {{ ACTION_LABELS[action] }}
                </button>
              </template>
              <button
                v-if="d.status === 'PENDING_TRIAGE'"
                type="button"
                class="ghost"
                @click="pullSuggestion(d)"
              >
                同步建议
              </button>
              <button type="button" class="ghost" @click="openRoom(d)">协同房间</button>
            </td>
          </tr>
          <tr v-if="defects.length === 0">
            <td colspan="6" class="dim">还没有缺陷</td>
          </tr>
        </tbody>
      </table>

      <div v-if="triagingId !== null" class="triage">
        <strong>分诊缺陷 #{{ triagingId }}</strong>
        <div class="form-grid">
          <input v-model.number="triageAssignee" type="number" min="1" placeholder="指派处理人 ID" />
          <input v-model="triageModule" placeholder="模块（可空）" />
          <input v-model="triageNote" placeholder="分诊备注（可空）" />
        </div>
        <button
          type="button"
          @click="confirmTriage(defects.find((d) => d.id === triagingId)!)"
        >
          确认分诊
        </button>
        <button type="button" class="ghost" @click="triagingId = null">取消</button>
      </div>
    </div>

    <div v-if="roomBinding" class="card">
      <h3>协同房间：{{ roomBinding.roomId }}（{{ activeDefect?.title }}）</h3>
      <div class="statuses">
        <span v-for="(status, name) in statuses" :key="name" class="badge">
          {{ name }} · {{ status.kind }} · {{ status.detail }}
        </span>
      </div>
      <div class="messages">
        <div
          v-for="m in messages"
          :key="m.id"
          class="message"
          :class="{ 'message--human': m.kind === 'human' }"
        >
          <div class="message__head">
            <strong>{{ m.from }}</strong>
            <span v-if="m.round !== null" class="dim">R{{ m.round }}</span>
            <span v-if="m.late" class="badge">迟到</span>
            <button
              v-if="m.kind === 'human' && !m.retracted && !m.id.startsWith('echo-')"
              type="button"
              class="ghost"
              @click="retract(m.id)"
            >
              撤回
            </button>
          </div>
          <div class="message__body">
            <span v-if="m.retracted" class="dim">已撤回</span>
            <template v-else>{{ m.text }}</template>
          </div>
        </div>
        <div v-if="messages.length === 0" class="dim">还没有消息</div>
      </div>
      <div class="composer">
        <input
          v-model="messageText"
          placeholder="在协同房间里说点什么（@成员 定向）"
          @keyup.enter="sendMessage"
        />
        <button type="button" @click="sendMessage">发送</button>
      </div>
    </div>
  </section>
</template>

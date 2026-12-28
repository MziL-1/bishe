<script setup lang="ts">
import { onMounted, ref } from "vue";
import { fetchHealth, type HealthInfo } from "./api/http";

const health = ref<HealthInfo | null>(null);
const error = ref<string | null>(null);

onMounted(async () => {
  try {
    health.value = await fetchHealth();
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e);
  }
});
</script>

<template>
  <div class="layout">
    <aside class="sidebar">
      <h1>缺陷分诊系统</h1>
      <nav>
        <span class="nav-item nav-item--active">团队缺陷分诊</span>
        <span class="nav-item">项目建档与知识库</span>
        <span class="nav-item">个人协作空间</span>
        <span class="nav-item">迭代统计</span>
      </nav>
    </aside>

    <main class="main">
      <header class="header">
        <h2>工作台</h2>
        <span v-if="health" class="status status--ok">后端已连接 · {{ health.service }}</span>
        <span v-else-if="error" class="status status--err">后端未连接：{{ error }}</span>
        <span v-else class="status">检查后端…</span>
      </header>

      <section class="card">
        <h3>下一步（W1）</h3>
        <ul>
          <li>登录与 RBAC</li>
          <li>项目建档与项目知识库</li>
          <li>缺陷 CRUD 与状态机（待分诊 → 已分诊 → 处理中 → 待验收 → 已关闭 / 已打回）</li>
          <li>项目 / 缺陷 ↔ Node 房间映射（<code>proj:&lt;id&gt;</code>、<code>goal:&lt;id&gt;</code>）</li>
        </ul>
      </section>
    </main>
  </div>
</template>

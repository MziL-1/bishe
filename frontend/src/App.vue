<script setup lang="ts">
import { onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { fetchHealth, getToken, type HealthInfo } from "./api/http";
import { logout, me, type AuthUser } from "./api/auth";

const route = useRoute();
const router = useRouter();
const health = ref<HealthInfo | null>(null);
const error = ref<string | null>(null);
const user = ref<AuthUser | null>(null);

onMounted(async () => {
  try {
    health.value = await fetchHealth();
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e);
  }
  if (getToken()) {
    try {
      user.value = await me();
    } catch (e) {
      error.value = e instanceof Error ? e.message : String(e);
    }
  }
});

async function signOut(): Promise<void> {
  await logout();
  user.value = null;
  await router.push("/login");
}
</script>

<template>
  <div class="layout">
    <aside v-if="route.name !== 'login'" class="sidebar">
      <h1>缺陷分诊系统</h1>
      <nav>
        <router-link class="nav-item" to="/defects">团队缺陷分诊</router-link>
        <router-link class="nav-item" to="/projects">项目建档与知识库</router-link>
        <router-link class="nav-item" to="/personal">个人协作空间</router-link>
        <span class="nav-item nav-item--disabled">迭代统计</span>
      </nav>
      <div v-if="user" class="sidebar__user">
        <span>{{ user.displayName }} · {{ user.roles.join("/") }}</span>
        <button type="button" @click="signOut">退出</button>
      </div>
    </aside>

    <main class="main">
      <header class="header">
        <h2>
          {{
            route.name === "projects"
              ? "项目建档"
              : route.name === "personal"
                ? "个人协作空间"
                : route.name === "login"
                ? "账号"
                : "工作台"
          }}
        </h2>
        <span v-if="health" class="status status--ok">
          后端已连接 · {{ health.service }}
        </span>
        <span v-else-if="error" class="status status--err">
          后端未连接：{{ error }}
        </span>
        <span v-else class="status">检查后端…</span>
      </header>

      <router-view />
    </main>
  </div>
</template>

<style scoped>
.sidebar__user {
  margin-top: auto;
  padding-top: 16px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 12px;
  color: #6b7280;
}
.sidebar__user button {
  padding: 6px 10px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
}
.nav-item--disabled {
  opacity: 0.45;
}
</style>

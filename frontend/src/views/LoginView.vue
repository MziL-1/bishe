<script setup lang="ts">
import { ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { login, register, type AuthUser } from "../api/auth";

const router = useRouter();
const route = useRoute();

const mode = ref<"login" | "register">("login");
const username = ref("");
const password = ref("");
const displayName = ref("");
const email = ref("");
const role = ref("PERSONAL_USER");
const error = ref<string | null>(null);
const busy = ref(false);

const ROLES = [
  "ADMIN",
  "PROJECT_OWNER",
  "DEVELOPER",
  "TESTER",
  "PERSONAL_USER",
];

async function submit(): Promise<void> {
  error.value = null;
  busy.value = true;
  try {
    let user: AuthUser;
    if (mode.value === "login") {
      user = (await login(username.value.trim(), password.value)).user;
    } else {
      user = (
        await register({
          username: username.value.trim(),
          password: password.value,
          displayName: displayName.value.trim() || username.value.trim(),
          email: email.value.trim() || undefined,
          role: role.value,
        })
      ).user;
    }
    const redirect = route.query.redirect;
    await router.push(typeof redirect === "string" ? redirect : "/defects");
    void user;
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e);
  } finally {
    busy.value = false;
  }
}
</script>

<template>
  <section class="login">
    <h1>{{ mode === "login" ? "登录" : "注册" }}</h1>
    <div class="login__tabs">
      <button
        type="button"
        :class="{ active: mode === 'login' }"
        @click="mode = 'login'; error = null"
      >
        登录
      </button>
      <button
        type="button"
        :class="{ active: mode === 'register' }"
        @click="mode = 'register'; error = null"
      >
        注册
      </button>
    </div>

    <form class="login__form" @submit.prevent="submit">
      <label>
        用户名
        <input v-model="username" required autocomplete="username" />
      </label>
      <label>
        密码
        <input
          v-model="password"
          type="password"
          required
          autocomplete="current-password"
        />
      </label>
      <template v-if="mode === 'register'">
        <label>
          显示名
          <input v-model="displayName" />
        </label>
        <label>
          邮箱
          <input v-model="email" type="email" />
        </label>
        <label>
          角色
          <select v-model="role">
            <option v-for="r in ROLES" :key="r" :value="r">{{ r }}</option>
          </select>
        </label>
      </template>
      <p v-if="error" class="error">{{ error }}</p>
      <button type="submit" :disabled="busy">
        {{ busy ? "处理中…" : mode === "login" ? "登录" : "注册并进入" }}
      </button>
    </form>
  </section>
</template>

<style scoped>
.login {
  max-width: 380px;
  margin: 48px auto;
  padding: 24px;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
}
.login h1 {
  margin: 0 0 16px;
  font-size: 20px;
}
.login__tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 16px;
}
.login__tabs button {
  flex: 1;
  padding: 8px;
  border: 1px solid #d1d5db;
  background: #f9fafb;
  border-radius: 6px;
  cursor: pointer;
}
.login__tabs button.active {
  background: #2563eb;
  border-color: #2563eb;
  color: #fff;
}
.login__form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.login__form label {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 13px;
}
.login__form input,
.login__form select {
  padding: 8px;
  border: 1px solid #d1d5db;
  border-radius: 6px;
  font-size: 14px;
}
.login__form button[type="submit"] {
  padding: 10px;
  border: 0;
  border-radius: 6px;
  background: #2563eb;
  color: #fff;
  cursor: pointer;
}
</style>

import { createRouter, createWebHistory } from "vue-router";
import { getToken } from "../api/http";
import DefectBoard from "../views/DefectBoard.vue";
import LoginView from "../views/LoginView.vue";
import PersonalSpace from "../views/PersonalSpace.vue";
import ProjectsView from "../views/ProjectsView.vue";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/", redirect: "/defects" },
    { path: "/login", name: "login", component: LoginView, meta: { public: true } },
    { path: "/defects", name: "defects", component: DefectBoard },
    { path: "/projects", name: "projects", component: ProjectsView },
    { path: "/personal", name: "personal", component: PersonalSpace },
  ],
});

router.beforeEach((to) => {
  if (!to.meta.public && !getToken()) {
    return { name: "login", query: { redirect: to.fullPath } };
  }
  if (to.name === "login" && getToken()) {
    return { name: "defects" };
  }
  return true;
});

export default router;

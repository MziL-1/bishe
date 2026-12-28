# 基于多智能体协同的软件缺陷分诊与协同处理系统

毕设新项目（JavaWeb 业务层 + Vue 3 前端），底层复用现有 GroupChat Node/TS 多 Agent 协同服务作为独立微服务。
选题与分工依据：[`docs/thesis-proposal.md`](docs/thesis-proposal.md)；接口契约见 [`docs/javaweb-bridge-contract.md`](docs/javaweb-bridge-contract.md)。

## 目录结构

```
GroupChatThesis/
├─ backend/                  Spring Boot 3.4.1 + Java 21 + MyBatis-Plus 3.5.9
│  ├─ pom.xml
│  └─ src/main/java/com/groupchat/thesis/
│     ├─ ThesisApplication.java
│     ├─ common/             ApiResponse、全局异常
│     ├─ config/             CORS
│     ├─ health/             GET /api/health
│     ├─ defect/             缺陷状态机（待分诊→已分诊→处理中→待验收→已关闭|已打回）
│     ├─ domain/entity/      用户/角色/项目/版本/项目知识库/缺陷/房间/消息引用/任务/审计
│     ├─ domain/mapper/      MyBatis-Plus Mapper
│     └─ bridge/             Node 协同服务 HTTP 客户端（房间、消息、撤回、共享记忆）
├─ frontend/                 Vue 3 + Vite + TypeScript
├─ db/
│  ├─ schema.sql             建库建表（utf8mb4）
│  └─ seed.sql               内置角色
├─ docs/                      选题一页纸 + Node↔JavaWeb 接口契约（随仓库副本）
└─ README.md
```

## 本地启动

1. 初始化数据库（MySQL 8）：

   ```powershell
   mysql -uroot -p < db\schema.sql
   mysql -uroot -p groupchat_thesis < db\seed.sql
   ```

2. 启动 Node 协同服务（默认已在 `127.0.0.1:7311`）：

   ```powershell
   cd D:\GroupChat
   npm run build
   node dist/index.js --no-tui
   ```

3. 启动后端（默认 `8080`，数据库连接用环境变量覆盖）：

   ```powershell
   cd D:\GroupChatThesis\backend
   $env:DB_PASSWORD = "你的MySQL密码"
   mvn spring-boot:run
   # 健康检查：http://127.0.0.1:8080/api/health
   ```

   可选环境变量：`DB_HOST`（默认 127.0.0.1）、`DB_PORT`（3306）、`DB_NAME`（groupchat_thesis）、`DB_USER`（root）、`GROUPCHAT_BRIDGE_URL`（http://127.0.0.1:7311）、`GROUPCHAT_TOKEN`（非回环绑定 Node 时必填）。

4. 启动前端（默认 `5173`，`/api` 代理到 8080）：

   ```powershell
   cd D:\GroupChatThesis\frontend
   npm install
   npm run dev
   ```

## 已完成

**项目骨架**
- 可编译、可启动的 Spring Boot 后端：健康检查、统一响应、异常处理、CORS、MyBatis-Plus 配置。
- 10 张业务表 + 10 个实体 + Mapper：用户/角色/项目/版本/项目知识库/缺陷/房间绑定/消息引用/任务/审计。
- Node 协同服务客户端（`GroupChatClient`）：`/api/state`、`/api/room/:id`、发消息、撤回、共享记忆、`POST /api/rooms`；token 只存后端。

**W1 · groupchat 负责部分（已完成）**
- 缺陷 CRUD 与状态机接口（`DefectController` / `DefectService`）：
  - `GET/POST /api/projects/{projectId}/defects`、`GET/PATCH/DELETE /api/defects/{id}`
  - `POST /api/defects/{id}/suggestion`（保存 Agent 预分诊建议，不改状态）
  - `POST /api/defects/{id}/triage`（负责人一键裁决：改严重度/模块/指派/备注，`待分诊→已分诊`）
  - `POST /api/defects/{id}/start`、`/submit-acceptance`、`/accept`、`/reject`、`/rework`
  - 规则：只有待分诊可删/存建议，已关闭不可改，状态流转只走状态机；Agent 不直接改状态。
- 缺陷 ↔ Node 房间映射与消息代理（`RoomBindingService` / `RoomController`）：
  - `POST/GET /api/defects/{id}/room`（幂等绑定 `defect-<id>`；Node 返回 409 时复用已有房间）
  - `GET /api/rooms/{roomId}`、`POST /api/rooms/{roomId}/messages`、`POST /api/rooms/{roomId}/retract`
- SSE 转发：`GET /api/events`（`GroupChatEventRelay` 订阅 Node `/api/events` 并重连，浏览器只连 JavaWeb）。
- 前端缺陷看板（`frontend/src/views/DefectBoard.vue`）：提缺陷、列表、分诊/开始/提交验收/通过/打回/重新处理、打开协同房间并实时看消息（含撤回、成员状态）。
- 单测 21 项全绿（状态机、缺陷服务、房间绑定、SSE 解析）。

**W1 · w 负责部分（已完成）**
- 登录与 RBAC：PBKDF2 口令哈希 + 24h Bearer token（内存会话）、`/api/auth/login|register|me|logout`、`AuthInterceptor` + `@RequireRole`；`/api/events` 支持 `?token=`。
- 项目/版本/知识库 CRUD，`POST /api/projects/{id}/knowledge/projection` 幂等建 `proj-<id>` 并全量投影共享记忆。
- 前端登录/注册、路由守卫、项目建档与知识库页。

**个人协作空间（已完成）**
- 后端 `personal/`：`GET/POST /api/goals`、`GET /api/goals/{roomId}`、`POST/PATCH/DELETE /api/goals/{roomId}/tasks`、`/start-task`（下发 `/task <目标>`）、`/stop-task`、`/messages`、`/export`（目标+子任务+房间消息汇总），按 `ownerUserId` 做归属校验（403）。
- 前端 `/personal`（`PersonalSpace.vue`）：建目标与房间、子任务状态切换、`/task` 启动/停止、房间消息与撤回、成员状态、导出 JSON。
- 与团队主线复用同一套 Node 房间隔离、轮次/迟到、撤回、问题面板与 SSE 事件流。

## 下一步

- 迭代统计与消息引用同步（`message_ref` 写入）、审计日志。
- 实库联调：导入 `db/schema.sql`、`db/seed.sql`，注册/登录 → 项目建档 → 知识库投影 → 提缺陷 → 预分诊/裁决 → 验收统计；个人空间建目标 → `/task` 接力 → 导出。

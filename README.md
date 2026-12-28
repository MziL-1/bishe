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

## 已完成（项目骨架）

- 可编译、可启动的 Spring Boot 后端：健康检查、统一响应、异常处理、CORS、MyBatis-Plus 配置。
- 10 张业务表 + 9 个实体 + Mapper：用户/角色/项目/版本/项目知识库/缺陷/房间绑定/消息引用/任务/审计。
- 缺陷状态机（纯 Java，带单测）：`待分诊→已分诊→处理中→待验收→已关闭|已打回`，打回可回到处理中。
- Node 协同服务客户端骨架（`GroupChatClient`）：对齐契约里的 `/api/state`、`/api/room/:id`、发消息、撤回、共享记忆；token 只存后端。
- Vue 3 前端骨架：标题、后端健康状态、下一阶段页面占位。

## 下一步（W1 起）

- 登录与 RBAC（JWT/会话、角色拦截）。
- 项目建档 + 知识库 CRUD，并投影到 Node 房间共享记忆（`PUT /api/room/:id/memory`，需先按契约在 Node 侧补该扩展接口）。
- 缺陷 CRUD 与状态机接口；项目/缺陷 ↔ `roomId` 映射（`proj:<id>` / `goal:<id>`）。
- SSE 事件接入（`/api/events`）与消息引用同步、个人空间 `/task` 对接。

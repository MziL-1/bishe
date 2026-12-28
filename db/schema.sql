-- 毕设业务库：基于多智能体协同的软件缺陷分诊与协同处理系统
-- MySQL 8.x / utf8mb4
-- 说明：聊天消息正文与附件以 Node 协同服务的 JSONL 历史为准，本库只保存业务实体与消息引用。

CREATE DATABASE IF NOT EXISTS groupchat_thesis
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;
USE groupchat_thesis;

-- 用户
CREATE TABLE IF NOT EXISTS sys_user (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  username      VARCHAR(64)  NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  display_name  VARCHAR(64)  NOT NULL,
  email         VARCHAR(128) NULL,
  status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 禁用',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 角色：ADMIN / PROJECT_OWNER / DEVELOPER / TESTER / PERSONAL_USER
CREATE TABLE IF NOT EXISTS sys_role (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  code        VARCHAR(32) NOT NULL,
  name        VARCHAR(64) NOT NULL,
  description VARCHAR(255) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sys_user_role (
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  PRIMARY KEY (user_id, role_id),
  CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
  CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES sys_role (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 项目
CREATE TABLE IF NOT EXISTS project (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  name        VARCHAR(128) NOT NULL,
  description TEXT         NULL,
  repo_url    VARCHAR(255) NULL,
  tech_stack  VARCHAR(255) NULL,
  owner_id    BIGINT       NOT NULL,
  status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / ARCHIVED',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_project_owner (owner_id),
  CONSTRAINT fk_project_owner FOREIGN KEY (owner_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 版本 / 里程碑
CREATE TABLE IF NOT EXISTS project_version (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  project_id BIGINT       NOT NULL,
  name       VARCHAR(64)  NOT NULL,
  status     VARCHAR(16)  NOT NULL DEFAULT 'PLANNED' COMMENT 'PLANNED / ACTIVE / RELEASED',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_version_project_name (project_id, name),
  CONSTRAINT fk_version_project FOREIGN KEY (project_id) REFERENCES project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 项目知识库：项目建档时由负责人/Agent 沉淀，Agent 预分诊前读取
CREATE TABLE IF NOT EXISTS project_knowledge (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  project_id  BIGINT       NOT NULL,
  kind        VARCHAR(24)  NOT NULL COMMENT 'MODULE / OWNER / CONVENTION / DEFECT_HISTORY / DOC',
  title       VARCHAR(128) NOT NULL,
  content     TEXT         NOT NULL,
  module_name VARCHAR(64)  NULL,
  owner_name  VARCHAR(64)  NULL,
  updated_by  BIGINT       NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_knowledge_project (project_id),
  CONSTRAINT fk_knowledge_project FOREIGN KEY (project_id) REFERENCES project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 缺陷（状态机：PENDING_TRIAGE → TRIAGED → IN_PROGRESS → PENDING_ACCEPTANCE → CLOSED | REJECTED）
CREATE TABLE IF NOT EXISTS defect (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  project_id     BIGINT       NOT NULL,
  version_id     BIGINT       NULL,
  title          VARCHAR(200) NOT NULL,
  description    TEXT         NOT NULL,
  severity       VARCHAR(16)  NOT NULL DEFAULT 'MAJOR' COMMENT 'BLOCKER / CRITICAL / MAJOR / MINOR / TRIVIAL',
  status         VARCHAR(24)  NOT NULL DEFAULT 'PENDING_TRIAGE',
  reporter_id    BIGINT       NOT NULL,
  assignee_id    BIGINT       NULL,
  module_name    VARCHAR(64)  NULL,
  ai_suggestion  JSON         NULL COMMENT '预分诊建议：严重度/模块/指派/可能原因/置信度',
  triage_note    VARCHAR(500) NULL,
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  closed_at      DATETIME     NULL,
  PRIMARY KEY (id),
  KEY idx_defect_project_status (project_id, status),
  CONSTRAINT fk_defect_project FOREIGN KEY (project_id) REFERENCES project (id),
  CONSTRAINT fk_defect_reporter FOREIGN KEY (reporter_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 房间绑定：roomId 与业务实体 1:1（一个 OpenCode 会话只属于一个房间）
CREATE TABLE IF NOT EXISTS collaboration_room (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  room_id       VARCHAR(64)  NOT NULL COMMENT 'Node 侧 roomId：proj:<projectId> / goal:<goalId> / defect:<defectId>',
  scope_type    VARCHAR(16)  NOT NULL COMMENT 'TEAM_DEFECT / PERSONAL_GOAL',
  project_id    BIGINT       NULL,
  defect_id     BIGINT       NULL,
  goal_title    VARCHAR(200) NULL,
  owner_user_id BIGINT       NOT NULL,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_room_id (room_id),
  CONSTRAINT fk_room_project FOREIGN KEY (project_id) REFERENCES project (id),
  CONSTRAINT fk_room_owner FOREIGN KEY (owner_user_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 消息引用：正文/附件以 Node 历史为准，这里保存用于检索、审计与撤回同步的外键
CREATE TABLE IF NOT EXISTS message_ref (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  room_id         VARCHAR(64)  NOT NULL,
  node_message_id VARCHAR(64)  NOT NULL,
  sender          VARCHAR(64)  NOT NULL,
  kind            VARCHAR(16)  NOT NULL COMMENT 'human / agent',
  round_no        INT          NULL,
  late            TINYINT(1)   NOT NULL DEFAULT 0,
  retracted       TINYINT(1)   NOT NULL DEFAULT 0,
  text_excerpt    VARCHAR(500) NULL,
  sent_at         DATETIME(3)  NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_message_room_node (room_id, node_message_id),
  KEY idx_message_room_time (room_id, sent_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 任务（个人协作空间：目标拆解出的子任务）
CREATE TABLE IF NOT EXISTS task_item (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  room_id        VARCHAR(64)  NOT NULL,
  goal_title     VARCHAR(200) NOT NULL,
  title          VARCHAR(200) NOT NULL,
  status         VARCHAR(16)  NOT NULL DEFAULT 'TODO' COMMENT 'TODO / DOING / DONE',
  assignee_agent VARCHAR(64)  NULL,
  sort_no        INT          NOT NULL DEFAULT 0,
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_task_room (room_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 审计日志
CREATE TABLE IF NOT EXISTS audit_log (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       NULL,
  action      VARCHAR(64)  NOT NULL,
  target_type VARCHAR(32)  NOT NULL,
  target_id   VARCHAR(64)  NULL,
  detail      JSON         NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_audit_user_time (user_id, created_at),
  KEY idx_audit_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

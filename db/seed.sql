-- 内置角色（对应选题方案里的受众）
USE groupchat_thesis;

INSERT IGNORE INTO sys_role (code, name, description) VALUES
  ('ADMIN',         '管理员',     '用户/角色权限、Agent 成员与模型配置、轮次与熔断策略、审计日志'),
  ('PROJECT_OWNER', '项目负责人', '建项目/版本、项目建档、分诊一键裁决、派单与验收、统计导出'),
  ('DEVELOPER',     '开发成员',   '提缺陷、认领与提交修复、群内提问、回答 Agent 短问题、撤回误发消息'),
  ('TESTER',        '测试成员',   '提缺陷（文字+图片）、验证修复、验收辅助'),
  ('PERSONAL_USER', '个人用户',   '个人空间：建目标、调度 Agent、图文输入、撤回回退、导出结果');

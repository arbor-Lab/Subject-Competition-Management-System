INSERT INTO sys_roles (id, role_name, role_code, description)
VALUES
  (1, '管理员', 'ROLE_ADMIN', '系统管理员'),
  (2, '教师', 'ROLE_TEACHER', '教师角色'),
  (3, '学生', 'ROLE_STUDENT', '学生角色'),
  (4, '评审专家', 'ROLE_EXPERT', '评审专家角色'),
  (5, '院系管理员', 'ROLE_DEPT_ADMIN', '院系管理员角色');

INSERT INTO sys_users (uid, password, email, phone, nickname, avatar, last_login_time, status, create_time, update_time)
VALUES (
  '2024013001',
  '$2a$10$2jsWlGfnM3POQ/lVpIF0HO8bQEJjcQIvLH4f7kd5gQ8cT3rwNv6JS',
  '2024013001@example.com',
  NULL,
  '测试学生',
  '/api/files/view/test-avatar.png',
  NULL,
  TRUE,
  CURRENT_TIMESTAMP,
  CURRENT_TIMESTAMP
);

INSERT INTO sys_user_roles (user_id, role_id)
VALUES ('2024013001', 3);

INSERT INTO user_profiles (user_id, department_id, real_name, major, grade, title, introduction)
VALUES (
  '2024013001',
  NULL,
  '测试学生',
  '软件工程',
  '2024级',
  NULL,
  '用于集成测试的基础画像'
);

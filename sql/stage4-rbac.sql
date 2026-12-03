-- ============================================================
-- 阶段4：RBAC 权限模型（可重复执行）
-- 隔离策略：
--   sys_dept / sys_role / sys_user      按 tenant_id 隔离
--   sys_menu                             全局表（平台统一菜单，不隔离）
--   sys_user_role / sys_role_menu        关联表，无 tenant_id，靠 user_id/role_id 关联
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_dept (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id  BIGINT       NOT NULL COMMENT '租户id',
    parent_id  BIGINT       NOT NULL DEFAULT 0 COMMENT '上级部门',
    name       VARCHAR(50)  NOT NULL COMMENT '部门名',
    sort       INT          NOT NULL DEFAULT 0,
    status     TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    created_at DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_dept_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='部门表';

CREATE TABLE IF NOT EXISTS sys_role (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    tenant_id  BIGINT      NOT NULL,
    name       VARCHAR(50) NOT NULL COMMENT '角色名',
    code       VARCHAR(50) NOT NULL COMMENT '角色编码',
    data_scope TINYINT     NOT NULL DEFAULT 4 COMMENT '数据范围 1全部 2本部门 3本部门及以下 4仅本人',
    status     TINYINT     NOT NULL DEFAULT 1,
    created_at DATETIME    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_tenant_code (tenant_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

CREATE TABLE IF NOT EXISTS sys_menu (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    parent_id BIGINT       NOT NULL DEFAULT 0,
    name      VARCHAR(50)  NOT NULL COMMENT '名称',
    perm_code VARCHAR(100) DEFAULT NULL COMMENT '权限标识，如 user:list',
    type      TINYINT      NOT NULL DEFAULT 2 COMMENT '1目录 2菜单 3按钮',
    path      VARCHAR(100) DEFAULT NULL COMMENT '前端路由',
    sort      INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='菜单/权限点（全局）';

CREATE TABLE IF NOT EXISTS sys_user_role (
    id      BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户-角色';

CREATE TABLE IF NOT EXISTS sys_role_menu (
    id      BIGINT NOT NULL AUTO_INCREMENT,
    role_id BIGINT NOT NULL,
    menu_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-菜单';

-- ---------------- 初始化数据 ----------------

-- 菜单（全局，平台统一）
INSERT IGNORE INTO sys_menu (id, parent_id, name, perm_code, type, path, sort) VALUES
(1, 0, '系统管理', NULL,         1, '/system',        1),
(2, 1, '用户管理', 'user:list',  2, '/system/user',   1),
(3, 1, '部门管理', 'dept:list',  2, '/system/dept',   2),
(4, 1, '角色管理', 'role:list',  2, '/system/role',   3),
(5, 2, '新增用户', 'user:add',   3, NULL,             1),
(6, 2, '删除用户', 'user:delete',3, NULL,             2),
(7, 0, '报表中心', NULL,         1, '/report',        2),
(8, 7, '报表查看', 'report:view',2, '/report/view',   1);

-- 部门
INSERT IGNORE INTO sys_dept (id, tenant_id, parent_id, name, sort) VALUES
(1, 1, 0, '技术部', 1),
(2, 1, 0, '市场部', 2),
(3, 2, 0, '运营部', 1);

-- 角色
INSERT IGNORE INTO sys_role (id, tenant_id, name, code, data_scope) VALUES
(1, 1, '超级管理员', 'super_admin', 1),
(2, 1, '部门管理员', 'dept_admin',  2),
(3, 1, '普通员工',   'staff',       4),
(4, 2, '超级管理员', 'super_admin', 1);

-- sys_user 的 dept_id 由脚本按需 ALTER，见下
UPDATE sys_user SET dept_id = 1 WHERE tenant_id = 1 AND username = 'admin';

-- 用户（密码统一明文 123456，教学项目）
INSERT IGNORE INTO sys_user (id, tenant_id, dept_id, username, password, nickname) VALUES
(1001, 1, 1, 'zhangsan', '123456', '张三'),
(1002, 1, 2, 'lisi',     '123456', '李四'),
(1003, 2, 3, 'wangwu',   '123456', '王五');

-- 用户-角色
INSERT IGNORE INTO sys_user_role (user_id, role_id) VALUES
(1,    1),   -- admin     -> 租户A 超管
(1001, 2),   -- zhangsan  -> 租户A 部门管理员
(1002, 3),   -- lisi      -> 租户A 普通员工
(1003, 4);   -- wangwu    -> 租户B 超管

-- 角色-菜单
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES
(1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8),   -- 超管：全部
(2,1),(2,2),(2,3),(2,5),                            -- 部门管理员：用户/部门管理 + 新增，无删除、无角色管理
(3,2),(3,7),(3,8),                                  -- 普通员工：用户列表(只读) + 报表
(4,1),(4,2),(4,3),(4,4),(4,5),(4,6),(4,7),(4,8);    -- 租户B 超管：全部

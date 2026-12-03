# SaaS 多租户隔离平台

一个用于学习与面试展示的 SaaS 多租户骨架项目，完整实现 **「租户间数据隔离」+「租户内数据权限」** 两层权限模型。

核心目标：业务代码不写一行 `where tenant_id = ?`，也能保证 A 租户永远看不到 B 租户的数据。

---

## 功能

| 阶段 | 内容 | 状态 |
|---|---|---|
| 1 | Spring Boot + MyBatis-Plus 基础 CRUD | ✅ |
| 2 | 共享表 + `tenant_id` 租户隔离（SQL 自动改写） | ✅ |
| 3 | JWT 登录鉴权 + 拦截器自动填充租户上下文 | ✅ |
| 4 | RBAC 权限模型 + 数据权限（部门维度） | ✅ |
| 5 | Redis 缓存租户隔离（key 加租户前缀） | ✅ |
| 6 | 文档与方案对比 | ✅ |

## 技术栈

| 组件 | 版本 | 用途 |
|---|---|---|
| JDK | 21 | |
| Spring Boot | 4.0.10 | Web、依赖注入 |
| MyBatis-Plus | 3.5.18 | ORM + 多租户插件 |
| `mybatis-plus-jsqlparser` | 3.5.18 | 多租户/分页插件实现所在模块 |
| MySQL | 8.0 | 业务库 |
| Redis | 5.0+ | 缓存 |
| jjwt | 0.12.6 | JWT 签发与校验 |
| Lombok | - | |

> Spring Boot 4 使用 Jackson 3（包名 `tools.jackson`），与本项目无关，但自定义序列化时要注意。
> MyBatis-Plus 3.5.13+ 把 `IService` / `ServiceImpl` 挪到了 `com.baomidou.mybatisplus.spring.service` 包下。

---

## 快速开始

### 1. 准备环境

- JDK 21
- MySQL 8.0
- Redis（默认 `127.0.0.1:6379`，无密码）

### 2. 初始化数据库

```bash
mysql -uroot -p < sql/init-all.sql
```

脚本会创建库 `saas_tenant`、全部表、两个租户的演示数据，以及应用账号 `boot / 123456`。脚本幂等，可重复执行。

### 3. 修改配置

`src/main/resources/application.properties`：

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/saas_tenant?...
spring.datasource.username=boot
spring.datasource.password=123456
spring.data.redis.host=127.0.0.1
spring.data.redis.port=6379
jwt.secret=至少32字节的随机字符串
```

### 4. 启动

```bash
mvn spring-boot:run
```

默认端口 `8080`。

### 5. 启动前端（可选）

Vue 3 + Element Plus，开发端口 `5173`，通过 Vite 代理转发 `/api` 到 `8080`。

```bash
cd frontend
npm install
npm run dev
```

打开 http://localhost:5173 。

界面能力：

- 动态菜单：左侧菜单完全来自 `/auth/me` 返回的菜单树，换账号会变
- 按钮级权限：没有 `user:add` / `user:delete` 权限点，按钮不渲染
- 数据隔离可视化：概览页直接显示当前身份能看到几条用户数据
- 用户管理：新增 / 编辑 / 删除，走真实的接口与权限校验

也可以直接访问 http://localhost:8080 使用内置的单文件调试台（`src/main/resources/static/index.html`），无需 Node 环境。

### 6. 登录拿 token

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"tenantCode":"tenant_a","username":"admin","password":"123456"}'
```

返回：

```json
{
  "token": "eyJhbGciOiJIUzM4NCJ9...",
  "userId": 1,
  "tenantId": 1,
  "username": "admin"
}
```

带 token 访问业务接口：

```bash
curl http://localhost:8080/users -H "Authorization: Bearer <token>"
```

### 演示账号

密码统一 `123456`。

| 租户 | 用户名 | 角色 | 数据范围 | 能看到的数据 |
|---|---|---|---|---|
| tenant_a | admin | 超级管理员 | 全部 | 租户A 全部用户 |
| tenant_a | zhangsan | 部门管理员（技术部） | 本部门 | 技术部用户 |
| tenant_a | lisi | 普通员工（市场部） | 仅本人 | 只有自己 |
| tenant_b | wangwu | 超级管理员 | 全部 | 租户B 全部用户 |

---

## 架构

### 请求链路

```mermaid
flowchart TD
    C[Client] -->|Authorization: Bearer JWT| I1[TenantInterceptor]
    I1 -->|解析 JWT<br/>写入 TenantContext + LoginUserHolder| I2[PermissionInterceptor]
    I2 -->|校验 @RequirePerm| Ctl[Controller]
    Ctl --> Svc[Service]
    Svc --> MP[MyBatis-Plus]
    MP -->|TenantLineInnerInterceptor<br/>自动拼 WHERE tenant_id = ?| DB[(MySQL)]
    Svc --> Cache[TenantCacheService]
    Cache -->|key = cache:tenantId:biz:id| R[(Redis)]
    I1 -.afterCompletion 清理 ThreadLocal.-> C
```

关键：**租户条件不是业务代码写的**，而是 `TenantLineInnerInterceptor` 在 SQL 执行前用 JSqlParser 改写语法树加上去的。

### 数据模型

```mermaid
erDiagram
    sys_tenant ||--o{ sys_user : "tenant_id"
    sys_tenant ||--o{ sys_dept : "tenant_id"
    sys_tenant ||--o{ sys_role : "tenant_id"
    sys_dept   ||--o{ sys_user : "dept_id"
    sys_user   ||--o{ sys_user_role : "user_id"
    sys_role   ||--o{ sys_user_role : "role_id"
    sys_role   ||--o{ sys_role_menu : "role_id"
    sys_menu   ||--o{ sys_role_menu : "menu_id"

    sys_tenant {
        bigint id PK
        varchar name
        varchar code UK
        tinyint status
    }
    sys_user {
        bigint id PK
        bigint tenant_id
        bigint dept_id
        varchar username
        varchar password
    }
    sys_dept {
        bigint id PK
        bigint tenant_id
        bigint parent_id
        varchar name
    }
    sys_role {
        bigint id PK
        bigint tenant_id
        varchar code
        tinyint data_scope
    }
    sys_menu {
        bigint id PK
        varchar perm_code
        tinyint type
    }
    sys_user_role {
        bigint user_id
        bigint role_id
    }
    sys_role_menu {
        bigint role_id
        bigint menu_id
    }
```

### 表分类

| 类型 | 表 | 隔离方式 |
|---|---|---|
| 全局表 | `sys_tenant`、`sys_menu` | 无 `tenant_id`，插件 `ignoreTable` 跳过 |
| 业务表 | `sys_user`、`sys_dept`、`sys_role` | 带 `tenant_id`，SQL 自动改写 |
| 关联表 | `sys_user_role`、`sys_role_menu` | 无 `tenant_id`，靠 `user_id` / `role_id` 关联，`ignoreTable` |

---

## 两层权限模型

| | 租户隔离 | 数据权限 |
|---|---|---|
| 解决 | A 公司看不到 B 公司 | 同公司内，部门经理看不到别的部门 |
| 边界 | 硬边界（框架保证） | 软边界（业务规则） |
| 实现 | `tenant_id` + SQL 自动改写 | `sys_role.data_scope` + 部门树 |
| 失效后果 | 数据泄露事故 | 内部越权 |

数据范围取值：

| data_scope | 含义 | 实现 |
|---|---|---|
| 1 | 全部 | 不加条件 |
| 2 | 本部门 | `dept_id = 当前用户部门` |
| 3 | 本部门及以下 | 递归收集子部门，`dept_id IN (...)` |
| 4 | 仅本人 | `id = 当前用户` |

两者串联后，最终 SQL 形如：

```sql
SELECT * FROM sys_user WHERE tenant_id = 1 AND dept_id = 1
```

---

## 接口

| 方法 | 路径 | 权限点 | 说明 |
|---|---|---|---|
| POST | `/auth/login` | 匿名 | 登录，需传 `tenantCode` |
| GET | `/auth/me` | 登录 | 当前用户 + 角色 + 权限点 + 菜单树 |
| GET | `/users` | `user:list` | 用户列表，按 `dataScope` 过滤 |
| GET | `/users/{id}` | `user:list` | 用户详情，走 Redis 缓存 |
| POST | `/users` | `user:add` | 新增 |
| PUT | `/users` | `user:add` | 修改，同时删缓存 |
| DELETE | `/users/{id}` | `user:delete` | 删除，同时删缓存 |

**为什么登录必须传 `tenantCode`**：`sys_user` 的唯一索引是 `(tenant_id, username)`，不同租户可以有同名用户。只传用户名会 `selectOne` 查出多条。

---

## 目录结构

```
saas-tenant-platform/
├── sql/                         # 初始化脚本
├── docs/                        # 方案对比笔记
├── frontend/                    # Vue 3 + Element Plus 前端
│   ├── src/api/request.js       # axios 封装，自动带 token、统一处理 401/403
│   ├── src/store/auth.js        # token / 用户 / 权限点状态
│   ├── src/router/              # 路由与登录守卫
│   └── src/views/
│       ├── Login.vue            # 登录（含 4 个快捷账号）
│       ├── Layout.vue           # 动态菜单 + 顶栏
│       ├── Dashboard.vue        # 身份、权限点、可见数据概览
│       ├── UserList.vue         # 用户管理，按钮按权限渲染
│       └── Placeholder.vue      # 未实现模块的菜单演示占位
└── src/main/java/com/luonesy/saas/
    ├── cache/
    │   └── TenantCacheService       # 租户感知缓存，key 强制加前缀
    ├── config/
    │   ├── MybatisPlusConfig        # 多租户插件 + ignoreTable 清单
    │   └── WebMvcConfig             # 拦截器注册（顺序敏感）
    ├── controller/
    │   ├── AuthController           # 登录、当前用户信息
    │   └── SysUserController        # 用户 CRUD + 数据权限过滤
    ├── dto/
    │   ├── LoginRequest / LoginResponse
    │   └── MenuNode                 # 菜单树节点
    ├── entity/                      # SysTenant / SysUser / SysDept / SysRole / SysMenu
    ├── interceptor/
    │   ├── TenantInterceptor        # JWT -> TenantContext + LoginUserHolder
    │   └── PermissionInterceptor    # @RequirePerm 校验
    ├── mapper/                      # 含两个手写 JOIN 查询
    ├── security/
    │   ├── LoginUser / LoginUserHolder
    │   ├── RequirePerm              # 自定义权限注解
    │   ├── ApiException
    │   └── GlobalExceptionHandler   # 统一 401/403
    ├── service/
    │   ├── PermissionService        # 角色/权限点/菜单树加载
    │   └── SysUserService(Impl)
    ├── tenant/
    │   └── TenantContext            # ThreadLocal<Long> 租户上下文
    └── util/
        └── JwtUtil
```

---

## 关键设计决策

**1. 为什么选「共享表 + tenant_id」**

相比独立库 / 独立 Schema，共享表在成本、扩容、跨租户统计上有明显优势，代价是隔离强度依赖代码正确性。完整对比见 [docs/multi-tenant-comparison.md](docs/multi-tenant-comparison.md)。

**2. `ignoreTable` 清单必须精确**

```java
Set.of("sys_tenant", "sys_menu", "sys_user_role", "sys_role_menu")
```

漏一张 → 该表没有 `tenant_id` 列，插件拼条件直接 `Unknown column`；
多一张 → 该表悄悄失去隔离，成为数据泄露口子。

**3. 拦截器顺序不可交换**

`TenantInterceptor(order=1)` 必须在 `PermissionInterceptor(order=2)` 之前。因为加载角色、菜单都要查库，必须先有租户上下文，否则会查出**其他租户的角色**——直接是提权漏洞。

**4. `preHandle` 和 `afterCompletion` 都要清理**

`afterCompletion` 在 `preHandle` 返回 false 时不会执行，所以 `preHandle` 开头也兜底清一次。Tomcat 线程复用，脏 ThreadLocal 会导致下个请求读到上一个租户的数据。

**5. 缓存是隔离体系的第四层，也是最容易漏的一层**

命中缓存时不走 SQL，`TenantLineInnerInterceptor` 完全失效。因此 key 必须是 `cache:{tenantId}:{biz}:{id}`，且只能由 `TenantCacheService.buildKey()` 生成。

**6. 密码字段用 `@JsonProperty(access = WRITE_ONLY)`**

不是 `@JsonIgnore`。后者会让请求体里的密码也被忽略，导致新建用户收不到密码。

---

## 已知限制

这是一个学习项目，以下在生产环境必须补充：

- **密码明文**：应改为 BCrypt，并重置存量数据
- **单条数据越权**：`/users/{id}`、`PUT`、`DELETE` 只校验了权限点，没校验目标数据是否在当前用户的数据范围内
- **缓存击穿**：热点 key 过期瞬间会打穿到库，需要分布式锁或逻辑过期
- **缓存 TTL 固定**：没有随机抖动，大量 key 同时过期可能引发雪崩
- **权限每请求查库**：3 次 SQL，可接 Redis 缓存，但要注意权限变更时主动失效
- **没有租户管理接口**：`sys_tenant` 只能手工插入
- **无 refresh token / 黑名单**：token 签发后无法吊销，只能等过期
- **未使用 Spring Security**：拦截器方案便于学习，生产建议换 Security 的 FilterChain

---

## 文档

- [多租户隔离方案对比：独立库 / 独立 Schema / 共享表](docs/multi-tenant-comparison.md)

## License

MIT

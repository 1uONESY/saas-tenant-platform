# 多租户隔离方案对比：独立库 / 独立 Schema / 共享表

> 面向 SaaS 系统设计的数据隔离选型笔记，附本项目（`saas-tenant-platform`）的取舍说明。

## 0. 一句话结论

| 方案 | 一句话 |
|---|---|
| 独立库 | 每个租户一套数据库，隔离最强，成本和运维最重 |
| 独立 Schema | 一个实例多个库，隔离较强，运维中等 |
| 共享表 | 一张表存所有租户，靠 `tenant_id` 区分，成本最低，隔离最依赖代码 |

没有"最好"的方案，只有**匹配业务阶段的方案**。绝大多数 SaaS 从共享表起步，客户做大之后再"分层迁移"。

---

## 1. 三种方案长什么样

### 1.1 独立库（Database per Tenant）

```
MySQL 实例 A ── db_tenant_001（租户1的全部表）
MySQL 实例 B ── db_tenant_002（租户2的全部表）
MySQL 实例 C ── db_tenant_003（租户3的全部表）
```

每个租户一套完整的库，表结构完全相同。

**实现方式**：Spring 的 `AbstractRoutingDataSource` + `ThreadLocal`。

```java
public class TenantRoutingDataSource extends AbstractRoutingDataSource {
    @Override
    protected Object determineCurrentLookupKey() {
        return TenantContext.getTenantId();   // 返回 DataSource 的 key
    }
}
```

启动时把所有租户的 `DataSource` 注册进 `targetDataSources`，每个请求根据 `TenantContext` 路由。

### 1.2 独立 Schema（Schema per Tenant）

```
同一个 MySQL 实例
├── saas_tenant_001（租户1的表）
├── saas_tenant_002（租户2的表）
└── saas_tenant_003（租户3的表）
```

MySQL 里 schema 就是 database，所以技术上和"独立库"接近，区别是**共用一个实例和连接池**。

**实现方式**：两种。

- 连接级：每个租户一个 `DataSource` 指向不同 schema（本质还是路由）
- SQL 级：MyBatis 拦截器在表名前动态加 schema 前缀，如 `saas_tenant_001.sys_user`

第二种更省连接，但 SQL 改写复杂，跨 schema 的 JOIN 会很别扭。

### 1.3 共享表（Shared Table + tenant_id）

```
saas_tenant
├── sys_user    (id, tenant_id, username, ...)
├── sys_order   (id, tenant_id, ...)
└── sys_role    (id, tenant_id, ...)
```

所有租户的数据在同一张表，靠 `tenant_id` 列区分。

**实现方式**：SQL 改写。本项目的做法：

```java
interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
    @Override
    public Expression getTenantId() {
        return new LongValue(TenantContext.getTenantId());
    }
    @Override
    public boolean ignoreTable(String tableName) {
        return IGNORE_TABLES.contains(tableName.toLowerCase());
    }
}));
```

业务代码写 `selectList(null)`，实际执行的是 `SELECT ... WHERE tenant_id = 1`。

---

## 2. 对比

| 维度 | 独立库 | 独立 Schema | 共享表 |
|---|---|---|---|
| 隔离强度 | ★★★★★ 物理隔离 | ★★★★ 逻辑隔离（同实例） | ★★ 靠代码保证 |
| 单租户成本 | 最高（一套实例/库） | 中 | 最低（几乎为 0 边际成本） |
| 数据库连接数 | 租户数 × 池大小 | 可共用池 | 1 个池 |
| 新租户开通 | 建库 + 建表 + 初始化（分钟级） | 建 schema + 建表（秒级） | 插一行（毫秒级） |
| DDL 变更 | 逐库执行，N 次 | 逐 schema 执行，N 次 | 执行 1 次 |
| 跨租户统计 | 难（要聚合多库） | 中（同实例可 UNION） | 容易（直接 GROUP BY） |
| 单租户迁移 | 容易（整库导出） | 较容易 | 难（要按 tenant_id 导出） |
| 单租户故障影响 | 不影响他人 | 同实例可能受影响 | 全表都可能受影响 |
| 单租户数据量上限 | 单库上限（TB 级） | 单库上限 | 全表共享，易倾斜 |
| 数据倾斜（大客户） | 无影响 | 无影响 | 是核心痛点 |
| 合规（金融/医疗） | 容易过审 | 一般 | 较难 |
| 开发复杂度 | 高（路由、事务、连接管理） | 中高 | 低（一个插件搞定） |
| 适合规模 | 几十~几百大客户 | 几百~几千 | 几千~几十万 |

### 成本视角的真实差距

假设 1000 个租户、每租户 100MB 数据：

| 方案 | 实例数 | 年成本（粗估，按云 RDS 计） |
|---|---|---|
| 独立库 | 1000 个实例，或 1 个大实例开 1000 个库 | 极高，且连接数 1000×10=10000 起 |
| 独立 Schema | 1~10 个实例，1000 个 schema | 低 |
| 共享表 | 1~3 个实例 | 最低 |

**成本差距是量级的**，这是中小 SaaS 基本都选共享表的根本原因。

---

## 3. 三个方案分别怎么落地

### 3.1 独立库要解决的问题

1. **连接数爆炸**：1000 租户 × 每个池 10 连接 = 10000 连接，MySQL 默认 `max_connections` 只有 151。必须用连接池中间件（如 ShardingSphere-Proxy）或极限压缩池大小。
2. **DDL 变更**：加了字段要跑 1000 次。用 Flyway/Liquibase 的多数据源模式，或者自己写脚本批量执行 + 记录执行状态。
3. **事务边界**：跨租户事务几乎不可能，业务上要避免。
4. **新租户开通慢**：建库建表是分钟级操作，要异步化 + 进度反馈。
5. **监控碎片化**：1000 个库的慢查询、容量要统一采集。

### 3.2 独立 Schema 要解决的问题

1. **`information_schema` 压力**：几千个 schema 时元数据查询会变慢。
2. **连接复用**：同一连接切换 schema 用 `USE db`，但连接池归还时要切回默认库，容易漏。
3. **跨 schema 统计**：MySQL 不允许跨库 JOIN 走索引优化，报表要预聚合。
4. **备份粒度**：`mysqldump` 单库导出，但 1000 个库的备份窗口会很长。

### 3.3 共享表要解决的问题（本项目的战场）

见下一节，这是最需要工程纪律的一节。

---

## 4. 共享表方案的 14 个坑

按踩坑概率排序。

### 4.1 索引必须以 `tenant_id` 开头

```sql
-- 错：租户条件用不上索引
KEY idx_username (username)

-- 对：所有查询都带 tenant_id，联合索引要以它打头
KEY idx_tenant_username (tenant_id, username)
```

线上 500 万行、两个租户的数据，如果索引不带 `tenant_id`，每次查询都要跨租户扫描再过滤。

### 4.2 唯一键必须包含 `tenant_id`

```sql
-- 错：两个租户不能有同名用户
UNIQUE KEY uk_username (username)

-- 对：租户内唯一
UNIQUE KEY uk_tenant_username (tenant_id, username)
```

这是"多租户化"改造时最常见的一处遗漏，且**测试环境只有一个租户时永远不会暴露**。

### 4.3 自增主键会泄露商业数据

`id = 1000000` 意味着"全平台有 100 万条数据"，租户能据此推断平台规模。介意的话换雪花 ID 或号段模式。教学项目用自增无所谓。

### 4.4 关联表加不加 `tenant_id`

两种做法各有代价：

| 做法 | 优点 | 缺点 |
|---|---|---|
| 关联表也加 `tenant_id` | 查询安全，所有表都能过插件 | 冗余字段，有一致性风险（改租户忘改关联表） |
| 关联表不加 | 表结构干净 | **JOIN 时必须让租户条件落在主表上** |

本项目选第二种，所以菜单查询特意 `JOIN sys_role r`——只有主表在场，插件才有地方挂 `r.tenant_id = ?`。如果只 join 关联表，查出来的就是跨租户的菜单。

### 4.5 手写 SQL 必须给表起别名

插件拼的是 `别名.tenant_id`。多表 JOIN 时不加别名，会报 `Unknown column 'tenant_id'` 或拼错表。

### 4.6 全局表要精确排除

`sys_tenant`、`sys_menu`、字典表、配置表——这些表没有 `tenant_id` 列，必须进 `ignoreTable`。

**两个方向的错误都很致命**：

- 漏了 → `Unknown column 'tenant_id' in 'where clause'`，接口直接 500
- 多了 → 该表悄悄失去隔离，成为数据泄露口子，而且**日志里看起来一切正常**

### 4.7 插入时 `tenant_id` 不会回填到实体

插件改的是 SQL，不是对象。`user.getTenantId()` 仍然是 null。要拿值得自己 `set` 或重新查。

### 4.8 缓存 key 必须带租户

命中缓存时**根本不走 SQL**，插件完全失效。这是隔离体系的第四层，也是最容易漏的一层。

```
cache:{tenantId}:{biz}:{id}
```

而且 key 必须包含所有影响结果的变量：租户 + 数据范围 + 查询参数 + 分页。少一个就串数据。

### 4.9 异步线程拿不到租户

`@Async`、`CompletableFuture`、自定义线程池里，`ThreadLocal` 是空的。两个解法：

- `TaskDecorator` 在提交任务时复制上下文
- 或者把 `tenantId` 显式作为参数传进任务

### 4.10 定时任务要遍历租户

"每天凌晨清理过期数据"这种任务，必须 `for (租户 : 所有租户) { 设置上下文; 执行; 清理; }`，否则要么全表操作（危险），要么查不到数据。

### 4.11 消息队列要带租户

生产者把 `tenantId` 放进消息头，消费者取出后重设上下文再处理。否则消费端所有查询都会变成"无租户上下文"，取决于兜底值（本项目兜底 0，即查不到）。

### 4.12 文件存储要分目录

对象存储的 key 要带租户前缀：`oss/{tenantId}/avatar/{userId}.png`。否则租户能通过遍历路径拿到别人的文件（如果 ACL 没做好）。

### 4.13 数据倾斜

一个 VIP 客户的数据量可能是其他所有租户的总和。共享表方案下，它的查询会拖慢全局。

**解法是混合**：大客户单独迁到独立库（见第 6 节）。

### 4.14 单租户恢复困难

共享表里想恢复某个租户误删的数据，不能整表回滚（会回滚别人）。需要：

- 定期按 `tenant_id` 导出（逻辑备份）
- 或 Binlog 按 tenant_id 过滤回放（复杂）
- 或应用层做软删除 + 回收站

这是共享表**最被低估的代价**。

---

## 5. 决策流程

```
是否强合规要求（金融/医疗/政企）？
├── 是 → 独立库
└── 否 → 单租户数据量是否 > 100GB 或存在超大规模客户？
        ├── 是 → 独立 Schema 或混合
        └── 否 → 租户数量预期 > 1000？
                ├── 是 → 共享表（+ 大客户独立库）
                └── 否 → 独立 Schema 也行，看运维成本
```

简化版建议：

- **创业期 / MVP / 中小客户为主** → 共享表，别犹豫
- **已有几百个大客户、要过等保** → 独立库
- **两者都有** → 共享表 + 大客户独立库的混合模式

---

## 6. 混合模式：最终形态

真实的大型 SaaS 基本都是混合：

```
普通租户（99%）  → 共享表 pool
VIP 租户（1%）   → 独立库
```

架构上多一层"租户迁移能力"：

- 租户表里存 `db_type`（shared / dedicated）和 `db_url`
- 请求进来先查租户配置，决定走共享池还是专属库
- 支持在线迁移：把某租户的数据从共享表按 `tenant_id` 导出，导入独立库，改配置，切流量

代价是**两套代码路径**，测试矩阵翻倍。所以一般等业务真正需要时才做，不要一开始就上。

---

## 7. 本项目为什么选共享表

`saas-tenant-platform` 的目标是**展示多租户的核心机制**，不是解决上亿数据：

| 考虑点 | 结论 |
|---|---|
| 数据规模 | 演示数据，万级以内 |
| 租户数量 | 2 个演示租户 |
| 学习价值 | 共享表能完整展示"SQL 改写"这个最巧妙的机制 |
| 成本 | 一台 MySQL 足够 |
| 迁移成本 | 日后要做独立库，只需替换 DataSource 路由层，业务代码不变 |

最关键的一点：**共享表方案把隔离逻辑收敛到了插件和上下文，业务代码零侵入**。这正好是面试时最能体现设计能力的地方——"我怎么在不改业务代码的前提下做到隔离"。

如果一开始就选独立库，路由层会掩盖掉这个设计点。

---

## 8. 面试问答

**Q：你们系统怎么做的多租户隔离？**

> 共享表 + `tenant_id`。用 MyBatis-Plus 的 `TenantLineInnerInterceptor`，它在 SQL 执行前用 JSqlParser 把语法树改写，自动在 WHERE 上加 `tenant_id = ?`，业务代码完全无感知。租户上下文放在 ThreadLocal，由拦截器从 JWT 里解析后写入，请求结束清理。缓存层单独做隔离，key 强制带租户前缀，因为命中缓存不走 SQL，插件会失效。

**Q：为什么不选独立库？**

> 成本和运维。1000 个租户就是 1000 套库，连接数、DDL 变更、备份窗口都撑不住。我们客户以中小为主，单租户数据量不大，共享表的性价比最高。等出现超大客户，再把它单独迁到独立库，走混合模式。

**Q：共享表最怕什么？**

> 三件事：一是 `ignoreTable` 配错，表悄悄失去隔离；二是缓存或异步线程里丢了租户上下文，绕过了插件；三是唯一索引忘了带 `tenant_id`，导致不同租户不能有同名数据。这三个在测试环境只有单租户时都不会暴露。

**Q：怎么防止开发者忘记加租户条件？**

> 不靠自觉，靠机制。SQL 由插件统一改写，开发者没有选择；缓存 key 只能由封装的 `buildKey()` 生成，没有租户上下文直接抛异常；再加上代码评审检查清单和集成测试（用两个租户跑同一套用例，断言互不可见）。

**Q：跨租户统计怎么办？**

> 共享表反而是优势，直接 `GROUP BY tenant_id` 就行。独立库方案下要聚合多个数据源，通常得上数仓或 ETL。

**Q：租户数据怎么迁移/恢复？**

> 迁移：按 `tenant_id` 导出全量数据，导入目标库。恢复：共享表不能整表回滚，所以做按租户的逻辑备份，或者用软删除 + 回收站兜底。这是共享表最麻烦的地方，一般靠运维预案补。

---

## 9. 参考

- MyBatis-Plus 多租户插件文档：https://baomidou.com/plugins/tenant/
- 本项目实现：`MybatisPlusConfig`（插件）、`TenantContext`（上下文）、`TenantCacheService`（缓存隔离）

# workorder-flow 设计说明

> 设计稿 2026-12-19。作品二定位：工单流转，展示状态机、并发控制、幂等和定时任务。

## 目标与边界

- 目标：一个能演示「工单从创建到关闭」全过程的独立系统，重点不是功能多，而是状态变更的正确性。
- 边界：不做评论/附件，不做多级审批流，不做完整 RBAC（复用作品一思路，只保留简单角色字段），不做接口对接/Excel（作品三）。
- 独立仓库，独立前端，不依赖作品一代码运行。

## 状态机

```
PENDING 待处理 ──接单──▶ PROCESSING 处理中 ──解决──▶ RESOLVED 已解决 ──关闭──▶ CLOSED 已关闭
     │                         │                                                  ▲
     └──────────关闭───────────┴──────────────────────────────────────────────────┘
     └──────────超时自动关闭（定时任务，仅 PENDING）────────────────────────────┘
```

合法流转集中定义在 `OrderStatus.canTransitTo`：

- PENDING → PROCESSING / CLOSED
- PROCESSING → RESOLVED / CLOSED
- RESOLVED → CLOSED
- CLOSED → 无（终态）

每次流转都写一条 `work_order_log`，并更新 `resolved_at`（到 RESOLVED）或 `closed_at`（到 CLOSED）。

## 关键流程

### 1. 创建（幂等）

```
POST /workorders  Header: X-Request-Id: <UUID>
  1. Redis SETNX idem:workorder:create:<requestId> = PROCESSING，TTL 10 分钟
  2. 抢到：生成工单 → 插入 work_order → 插一条 CREATE 日志 → 把工单 id 写回 Redis
  3. 没抢到：读到已创建的工单 id → 返回同一张工单（幂等）
     读到 PROCESSING → 409「正在处理，请稍后重试」
  4. 创建过程中抛异常：删除幂等键，允许重试
```

数据库 `order_no` 唯一键作为最后一道保险。

### 2. 状态变更（条件更新 + 乐观锁）

```sql
UPDATE work_order
SET status = #{target}, version = version + 1, resolved_at/closed_at = ...
WHERE id = #{id} AND status = #{current} AND version = #{version}
```

- 先查出现有工单，用 `OrderStatus.canTransitTo` 判断目标状态是否合法；
- 更新时同时带 `status` 和 `version` 条件，影响 0 行 → 抛 409「工单状态已被其他人修改，请刷新后重试」；
- 状态更新和流转记录插入在同一个 `@Transactional` 方法里。

### 3. 超时自动关闭

`WorkOrderTimeoutJob` 每 10 秒扫描一次（可配置）：

1. Redis 锁 `lock:workorder:timeout-scan`（`SET NX PX` 30 秒），拿不到直接跳过本轮；
2. 查 `status='PENDING' AND timeout_at <= NOW()`，`limit 100`；
3. 逐条 `timeoutClose`：`UPDATE ... SET status='CLOSED' ... WHERE id=? AND status='PENDING'`，影响 1 行才写 TIMEOUT 日志；
4. finally 里用 Lua 脚本「比对 token 再删」释放锁。

> 局限：锁没有自动续期；如果一次扫描超过 30 秒可能被别的实例抢到锁，但由于关闭动作是幂等的条件更新，最终结果不会重复关闭。

## 权限

- 登录：`POST /auth/login`，BCrypt 校验密码，`StpUtil.login` 写 token 到 Redis db 1。
- 角色：`sys_user.role`（ADMIN / AGENT / VIEWER），`StpInterfaceImpl.getRoleList` 返回。
- 接口：`@SaCheckRole(value={"ADMIN","AGENT"}, mode=SaMode.OR)` 允许建单/状态操作；删除只允许 ADMIN。
- 前端：`auth.canWrite()` / `auth.canDelete()` 隐藏按钮；后端仍是最终防线。

## 目录

```
workorder-flow/
├── sql/schema.sql
├── src/main/java/com/example/workorder/
│   ├── WorkorderApplication.java
│   ├── common/      R、BusinessException、GlobalExceptionHandler、OrderStatus、OrderPriority、RedisLock
│   ├── config/      MybatisPlusConfig、SaTokenConfig、OpenApiConfig、PasswordConfig
│   ├── controller/  AuthController、WorkOrderController
│   ├── dto/ vo/ entity/ mapper/ security/
│   ├── job/         WorkOrderTimeoutJob
│   └── service/     AuthService、WorkOrderService（+impl）
└── frontend/        Vue 3 + Vite + Element Plus
```

## 表关系

- 一张工单对应多条 `work_order_log`（`order_id`）；没有物理外键，由应用层维护。
- `work_order` 有 `timeout_at` 索引（与 status 组成联合索引），方便超时扫描。

## 待改进

- 锁续期 / Redisson（目前够用）
- 重复请求返回同一工单只在 10 分钟幂等窗口内生效
- 角色只有三种，没有细粒度权限

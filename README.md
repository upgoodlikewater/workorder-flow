# workorder-flow

**工单流转系统** —— 状态机 + 条件更新/乐观锁 + 创建幂等 + 超时自动关闭。

**状态：已完成，本机可运行。**

## 功能

- 登录（BCrypt + Sa-Token token 存 Redis），角色只有三种：`ADMIN` / `AGENT` / `VIEWER`
- 工单的增删改查 + 分页筛选（状态、优先级、关键字）
- **状态机**：`PENDING` 待处理 → `PROCESSING` 处理中 → `RESOLVED` 已解决 → `CLOSED` 已关闭（另有 待处理→已关闭）
- **创建幂等**：请求头 `X-Request-Id` + Redis 占位，同一个 id 重复提交只会创建一张工单，并返回同一张工单
- **并发控制**：状态变更用条件更新（`where id=? and status=? and version=?`），影响 0 行就提示「被其他人修改，请刷新」
- **流转记录**：每次状态变更/修改都在同一个事务里追加一条 `work_order_log`
- **超时自动关闭**：定时任务扫描 `PENDING` 且超过 `timeout_at` 的工单，用 Redis 锁保证多实例只有一个在扫，用条件更新保证只关一次
- 独立前端：Vue 3 + Vite + Element Plus（登录、首页统计、工单列表/详情/操作）

## 页面截图

![工单列表](docs/screenshots/workorders.png)

*工单列表：状态 / 优先级筛选与流转操作*

![工单详情](docs/screenshots/workorder-detail.png)

*工单详情：基础信息与流转记录*

## 技术栈

Spring Boot 3.2.5（Java 17）、MyBatis-Plus 3.5.7、MySQL 8+、Redis、Sa-Token 1.38.0（只引 starter + redis-jackson，不做整套 RBAC）、Knife4j 4.5.0、Lombok、BCrypt（spring-security-crypto）。

## 快速开始

1. **导入数据库**：在 MySQL 客户端执行 `sql/schema.sql`（建库 `workorder_flow`、3 张表、演示用户和 1 条演示工单）。
2. **本机密码**：把 `src/main/resources/application-local.yml.example` 复制成 `application-local.yml`，填 MySQL 密码（Redis 默认 localhost:6379、db 1）。该文件不会提交。
3. **启动后端**：IDEA 运行 `WorkorderApplication`，或 `mvn spring-boot:run`；端口 **8081**，文档 http://localhost:8081/doc.html 。
4. **启动前端**：`cd frontend && npm install && npm run dev`，打开 http://localhost:5174 （Vite 把 `/auth`、`/workorders` 代理到 8081）。

演示账号：

| 账号 | 密码 | 角色 | 能做什么 |
|---|---|---|---|
| admin | Admin@123 | ADMIN | 全部操作（含删除已关闭工单） |
| agent | Agent@123 | AGENT | 创建、编辑、接单、解决、关闭 |
| viewer | Viewer@123 | VIEWER | 只读（按钮按角色隐藏） |

## 接口一览

| 方法 | 路径 | 角色 | 说明 |
|---|---|---|---|
| POST | `/auth/login` | 公开 | 登录，返回 token |
| GET | `/auth/me` | 登录 | 当前用户和角色 |
| GET | `/workorders` | 登录 | 分页（status / priority / keyword） |
| GET | `/workorders/stats` | 登录 | 各状态数量 |
| GET | `/workorders/{id}` | 登录 | 详情 + 流转记录 |
| POST | `/workorders` | ADMIN/AGENT | 创建（需要请求头 `X-Request-Id`，幂等） |
| PUT | `/workorders/{id}` | ADMIN/AGENT | 修改基础信息（仅 PENDING/PROCESSING） |
| POST | `/workorders/{id}/start` | ADMIN/AGENT | 接单 |
| POST | `/workorders/{id}/resolve` | ADMIN/AGENT | 解决 |
| POST | `/workorders/{id}/close` | ADMIN/AGENT | 关闭 |
| DELETE | `/workorders/{id}` | ADMIN | 删除（仅 CLOSED） |

统一响应 `{ code, msg, data }`；HTTP 状态码统一 200，错误看 `code`（400/401/403/404/409/500）。

## 表结构（3 张）

- `sys_user`：用户（username 唯一，password 存 BCrypt，role = ADMIN / AGENT / VIEWER）
- `work_order`：工单（order_no 唯一，status，version 乐观锁，timeout_at 超时时间，resolved_at/closed_at）
- `work_order_log`：流转记录（order_id、action、from_status、to_status、remark、操作人、时间）

## 关键设计

1. **状态机**：状态流转规则集中在 `OrderStatus.canTransitTo`（例如待处理不能直接变成已解决），避免状态判断散落在各处。
2. **并发控制**：状态变更使用条件更新（`update ... where id=? and status=? and version=?`），影响 0 行说明已被其他人修改，返回 409（乐观锁冲突）。
3. **创建幂等**：Redis `SETNX` 占位 `idem:...:<requestId>`；抢到后创建并写回工单 id，重复请求直接返回同一张工单；创建失败删 key 允许重试；数据库 `order_no` 唯一键兜底。
4. **定时任务与分布式锁**：Redis 锁（`SET NX PX` + Lua 脚本比对 token 后删除）保证同一时刻只有一个实例扫描；关闭动作再用 `where status='PENDING'` 条件更新保证只关一次。锁未实现自动续期，扫描任务在 30 秒 TTL 内完成。
5. **事务边界**：状态更新和流转记录插入在同一个 `@Transactional` 方法里，要么都成功要么都回滚。
6. **权限只有简单角色**：没有菜单/按钮级别的细粒度权限表，仅使用简单角色字段（ADMIN/AGENT/VIEWER），用 `@SaCheckRole` 校验，前端按角色隐藏按钮。

## 明确不做什么

- 不做评论/附件/标签
- 不做多级审批流、不接工作流引擎
- 不做完整的 RBAC
- 不做接口对接 / Excel 导入

## 核心代码入口

1. `sql/schema.sql`：三张表 + 演示数据
2. `workorder/common/OrderStatus.java`：状态枚举和合法流转
3. `workorder/service/impl/WorkOrderServiceImpl.java`：`create`（幂等）、`transit`（状态机 + 条件更新）、`timeoutClose`、`update`
4. `workorder/job/WorkOrderTimeoutJob.java` + `common/RedisLock.java`：分布式锁 + 超时扫描
5. `workorder/controller/WorkOrderController.java`：接口与 `@SaCheckRole`
6. `workorder/security/StpInterfaceImpl.java`：角色从哪来
7. `frontend/src/views/OrderList.vue`：列表、创建（`X-Request-Id`）、状态操作、详情时间线

## 测试

```bash
mvn test
```
当前 3 个用例：`OrderStatusTest`，只测状态流转规则，不依赖数据库/Redis。

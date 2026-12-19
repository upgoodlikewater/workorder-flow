-- =============================================================================
-- workorder-flow 初始化脚本（MySQL 8.0+）
-- 演示账号：
--   admin  / Admin@123  ADMIN  全部操作（含删除）
--   agent  / Agent@123  AGENT  创建、接单、解决、关闭
--   viewer / Viewer@123 VIEWER 只读
-- =============================================================================

CREATE DATABASE IF NOT EXISTS workorder_flow
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;
USE workorder_flow;

SET NAMES utf8mb4;

-- 1. 用户（精简版：不再拆 RBAC，只保留一个角色字段）
CREATE TABLE IF NOT EXISTS sys_user (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  username   VARCHAR(64)  NOT NULL                 COMMENT '登录名（唯一）',
  password   VARCHAR(100) NOT NULL                 COMMENT 'BCrypt 密码哈希',
  nickname   VARCHAR(64)  NOT NULL DEFAULT ''      COMMENT '昵称',
  role       VARCHAR(32)  NOT NULL DEFAULT 'VIEWER' COMMENT '角色：ADMIN / AGENT / VIEWER',
  status     TINYINT      NOT NULL DEFAULT 1       COMMENT '状态：1正常 0停用',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB COMMENT='用户表';

-- 2. 工单
CREATE TABLE IF NOT EXISTS work_order (
  id              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '工单ID',
  order_no        VARCHAR(32)   NOT NULL                COMMENT '工单号（唯一）',
  title           VARCHAR(128)  NOT NULL                COMMENT '标题',
  content         VARCHAR(1000) NOT NULL DEFAULT ''     COMMENT '描述',
  priority        VARCHAR(16)   NOT NULL DEFAULT 'MEDIUM' COMMENT '优先级：LOW / MEDIUM / HIGH',
  status          VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待处理 / PROCESSING处理中 / RESOLVED已解决 / CLOSED已关闭',
  version         INT           NOT NULL DEFAULT 0      COMMENT '乐观锁版本号，每次状态变更 +1',
  timeout_at      DATETIME      NOT NULL                COMMENT '超时时间：待处理超过该时间会被定时任务自动关闭',
  created_by      BIGINT        NOT NULL                COMMENT '创建人用户ID',
  created_by_name VARCHAR(64)   NOT NULL DEFAULT ''     COMMENT '创建人账号（冗余）',
  resolved_at     DATETIME      NULL                    COMMENT '解决时间',
  closed_at       DATETIME      NULL                    COMMENT '关闭时间',
  created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_status_timeout (status, timeout_at),
  KEY idx_created_by (created_by)
) ENGINE=InnoDB COMMENT='工单表';

-- 3. 工单流转记录（每次状态变更一条，只能追加）
CREATE TABLE IF NOT EXISTS work_order_log (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  order_id      BIGINT       NOT NULL                 COMMENT '工单ID',
  action        VARCHAR(16)  NOT NULL                 COMMENT '动作：CREATE / START / RESOLVE / CLOSE / TIMEOUT / UPDATE',
  from_status   VARCHAR(16)  NOT NULL DEFAULT ''      COMMENT '变更前状态',
  to_status     VARCHAR(16)  NOT NULL DEFAULT ''      COMMENT '变更后状态',
  remark        VARCHAR(255) NOT NULL DEFAULT ''      COMMENT '备注/处理说明',
  operator_id   BIGINT       NOT NULL DEFAULT 0       COMMENT '操作人ID，0 表示系统',
  operator_name VARCHAR(64)  NOT NULL DEFAULT ''      COMMENT '操作人名称',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (id),
  KEY idx_order_id (order_id)
) ENGINE=InnoDB COMMENT='工单流转记录表';

-- =============================================================================
-- 演示数据（密码为 BCrypt 哈希）
-- =============================================================================
INSERT INTO sys_user (id, username, password, nickname, role, status) VALUES
  (1, 'admin',  '$2b$10$yDc/wt9Jzi3V5fZi374Rze0Xtsj.r1VPN3z0ryKqIbG2CdEVX0wEW', '管理员', 'ADMIN',  1),
  (2, 'agent',  '$2b$10$rzPpY/iGNz.8Bj4ZkwmmgeCEWsqslgcAGUQX3Liu4QzYkLf27gI0u', '客服小满', 'AGENT', 1),
  (3, 'viewer', '$2b$10$kRL079PNZUJV553Y2Au5suS3hl7pDOptxqUgWM01aX8DiO/oz3A5q', '旁观者', 'VIEWER', 1);

-- 一条演示工单（48 小时后超时）
INSERT INTO work_order (id, order_no, title, content, priority, status, version, timeout_at, created_by, created_by_name)
VALUES (1, 'WO20261219000001', '打印机连不上', '研发部打印机状态显示离线，重启无效。', 'MEDIUM', 'PENDING', 0, DATE_ADD(NOW(), INTERVAL 2 DAY), 2, 'agent');

INSERT INTO work_order_log (order_id, action, from_status, to_status, remark, operator_id, operator_name)
VALUES (1, 'CREATE', '', 'PENDING', '创建工单', 2, 'agent');

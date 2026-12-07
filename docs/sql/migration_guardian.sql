-- 增量迁移：用户身份 + 监护人模块（在已有 finance_db 上执行一次）
-- mysql -uroot -p finance_db < docs/sql/migration_guardian.sql

USE finance_db;

ALTER TABLE `user`
  ADD COLUMN identity VARCHAR(20) DEFAULT NULL COMMENT 'MIDDLE_SCHOOL/COLLEGE/EMPLOYEE/BOSS/OTHER' AFTER role,
  ADD INDEX idx_identity (identity);

CREATE TABLE IF NOT EXISTS `guardian_invite` (
  id BIGINT NOT NULL AUTO_INCREMENT,
  ward_user_id BIGINT NOT NULL COMMENT '发起邀请的用户',
  code VARCHAR(8) NOT NULL COMMENT '6 位邀请码',
  expires_at DATETIME NOT NULL,
  used_at DATETIME DEFAULT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code),
  KEY idx_ward (ward_user_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='监护人邀请码';

CREATE TABLE IF NOT EXISTS `guardian_binding` (
  id BIGINT NOT NULL AUTO_INCREMENT,
  guardian_user_id BIGINT NOT NULL,
  ward_user_id BIGINT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / ACTIVE / REJECTED / UNBOUND',
  scope_json VARCHAR(255) NOT NULL DEFAULT '{}' COMMENT '用户授权可见范围',
  requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  activated_at DATETIME DEFAULT NULL,
  unbound_at DATETIME DEFAULT NULL,
  unbind_reason VARCHAR(200) DEFAULT NULL,
  unbound_by_role VARCHAR(16) DEFAULT NULL COMMENT 'USER / GUARDIAN / ADMIN',
  unbound_by_id BIGINT DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_guardian (guardian_user_id, status),
  KEY idx_ward (ward_user_id, status),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='监护关系';

CREATE TABLE IF NOT EXISTS `guardian_binding_log` (
  id BIGINT NOT NULL AUTO_INCREMENT,
  binding_id BIGINT NOT NULL,
  action VARCHAR(24) NOT NULL COMMENT 'REQUEST/APPROVE/REJECT/UNBIND/ADMIN_UNBIND/SCOPE_UPDATE',
  operator_id BIGINT DEFAULT NULL,
  operator_role VARCHAR(16) DEFAULT NULL,
  reason VARCHAR(200) DEFAULT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_binding (binding_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='监护关系操作日志';

CREATE TABLE IF NOT EXISTS `guardian_access_log` (
  id BIGINT NOT NULL AUTO_INCREMENT,
  binding_id BIGINT NOT NULL,
  guardian_user_id BIGINT NOT NULL,
  ward_user_id BIGINT NOT NULL,
  scene VARCHAR(32) NOT NULL DEFAULT 'INSIGHT',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_ward_time (ward_user_id, create_time),
  KEY idx_guardian_time (guardian_user_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='监护人访问审计';

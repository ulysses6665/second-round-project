-- 开发/演示前重置数据，保证每次运行结果一致
-- 前提：已用 01_schema.sql 建好表。下面第一段是「幂等升级」：
-- 旧库若还没有两级审批的 3 个新列，跑本脚本时自动补上；已有则跳过。
-- MySQL 8 不支持 ADD COLUMN IF NOT EXISTS，所以用 information_schema 判断 + 动态 SQL。
--
-- 第二段「彻底复位」清回演示起点：删光 4 张表的数据，把各表 AUTO_INCREMENT 全部归 1，
-- 再按 02_seed.sql 重建 3 名成员、项目 #1「传感器采购」及 3 条成员-项目关联。
-- 因此每次运行后编号都从 1 顺排：下一张申请单是 #1，新项目是 #2，新成员是 #4。
-- 注意：会删除演示期间新增的项目、成员、申请单；可重复执行、结果一致。

SET NAMES utf8mb4;

SET @db = DATABASE();

SET @sql_route = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'application' AND COLUMN_NAME = 'approval_route') = 0,
  'ALTER TABLE application ADD COLUMN approval_route VARCHAR(20) NOT NULL DEFAULT ''ONE_LEVEL'' COMMENT ''提交时定死的审批路径：ONE_LEVEL/TWO_LEVEL''',
  'SELECT 1 FROM DUAL WHERE 0'));
PREPARE st FROM @sql_route; EXECUTE st; DEALLOCATE PREPARE st;

SET @sql_l1 = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'application' AND COLUMN_NAME = 'l1_approver_id') = 0,
  'ALTER TABLE application ADD COLUMN l1_approver_id INT NULL COMMENT ''一级审批人''',
  'SELECT 1 FROM DUAL WHERE 0'));
PREPARE st FROM @sql_l1; EXECUTE st; DEALLOCATE PREPARE st;

SET @sql_l2 = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'application' AND COLUMN_NAME = 'l2_approver_id') = 0,
  'ALTER TABLE application ADD COLUMN l2_approver_id INT NULL COMMENT ''二级审批人''',
  'SELECT 1 FROM DUAL WHERE 0'));
PREPARE st FROM @sql_l2; EXECUTE st; DEALLOCATE PREPARE st;

-- 彻底复位（幂等）：先删有外键的子表，再删被引用的父表，四张表计数器全部归 1。
-- 归 1 必须在删空之后：MySQL 不允许把 AUTO_INCREMENT 设得比现存最大号还小，
-- 表里有行时 ALTER 会被自动抬回 MAX+1，等于白改。
DELETE FROM application;
DELETE FROM project_member;
DELETE FROM member;
DELETE FROM project;

ALTER TABLE application    AUTO_INCREMENT = 1;
ALTER TABLE project_member AUTO_INCREMENT = 1;
ALTER TABLE member         AUTO_INCREMENT = 1;
ALTER TABLE project        AUTO_INCREMENT = 1;

-- 按 02_seed.sql 重建初始数据（不显式写编号，让自增从 1 开始发号）。
INSERT INTO member (member_name, member_gender, member_college, member_student_id, member_role) VALUES
 ('小林',   '男', '计算机学院', '2026001', 'MEMBER'),
 ('王老师', '男', '计算机学院', 'T0001',   'TEACHER'),
 ('李财务', '女', '财务处',     'F0001',   'FINANCE');

INSERT INTO project (project_name, project_total, project_available, project_frozen, project_used)
VALUES ('传感器采购', 1000, 1000, 0, 0);

INSERT INTO project_member (project_id, member_id)
SELECT (SELECT MIN(project_id) FROM project), member_id FROM member ORDER BY member_id;

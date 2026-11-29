-- 开发/演示前重置数据，保证每次运行结果一致
UPDATE project
SET project_available = 1000, project_frozen = 0, project_used = 0
WHERE project_id = 1;

DELETE FROM application;
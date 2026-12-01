package com.example.demo.service;

import com.example.demo.entity.AppStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批业务：每一步都把「改项目金额」和「改申请状态」放在同一个事务里。
 *
 * 关键：这里必须用 JdbcTemplate，不能在方法里自己 dataSource.getConnection()。
 * JdbcTemplate 会通过 DataSourceUtils 取回 @Transactional 绑定到当前线程的
 * 那一条连接，两条 UPDATE 才算同一笔事务；自己拿连接会另开一条自动提交的连接。
 */
@Service
public class ApplicationService {

    private static final String APP_COLUMNS =
            "SELECT application_id, project_id, purpose, apply_amount, approve_amount, "
                    + "settled_amount, status, reason FROM application ";

    private static final RowMapper<Map<String, Object>> APP_ROW = (rs, n) -> {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("applicationId", rs.getInt("application_id"));
        m.put("projectId", rs.getInt("project_id"));
        m.put("purpose", rs.getString("purpose"));
        m.put("applyAmount", rs.getInt("apply_amount"));
        m.put("approveAmount", rs.getInt("approve_amount"));
        m.put("settledAmount", rs.getInt("settled_amount"));
        m.put("status", rs.getString("status"));
        m.put("reason", rs.getString("reason"));
        return m;
    };

    private static final RowMapper<Map<String, Object>> PROJECT_ROW = (rs, n) -> {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("projectId", rs.getInt("project_id"));
        m.put("available", rs.getInt("project_available"));
        m.put("frozen", rs.getInt("project_frozen"));
        m.put("used", rs.getInt("project_used"));
        return m;
    };

    private final JdbcTemplate jdbcTemplate;

    public ApplicationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 新建并提交申请：插入申请单 + 冻结金额，两条 SQL 同一事务。 */
    @Transactional
    public Map<String, Object> submit(int projectId, int memberId, String purpose, int applyAmount) {
        if (purpose == null || purpose.isBlank()) {
            throw new IllegalArgumentException("用途不能为空");
        }
        if (applyAmount <= 0) {
            throw new IllegalArgumentException("申请金额必须大于 0");
        }
        Integer available = availableOf(projectId);
        if (available == null) {
            throw new IllegalArgumentException("项目不存在：id=" + projectId);
        }
        if (applyAmount > available) {
            throw new IllegalArgumentException("申请金额 " + applyAmount + " 超过可用经费 " + available);
        }

        jdbcTemplate.update(
                "INSERT INTO application "
                        + "(project_id, member_id, purpose, apply_amount, approve_amount, settled_amount, status, reason) "
                        + "VALUES (?, ?, ?, ?, 0, 0, ?, NULL)",
                projectId, memberId, purpose, applyAmount, AppStatus.PENDING_L1.name());

        // LAST_INSERT_ID() 是连接级的；事务内 JdbcTemplate 复用同一条连接，所以取得到
        List<Integer> ids = jdbcTemplate.query("SELECT LAST_INSERT_ID()", (rs, n) -> rs.getInt(1));
        if (ids.isEmpty()) {
            throw new IllegalStateException("插入申请单后未取得自增 id");
        }
        int applicationId = ids.get(0);

        requireRows(updateMoney(projectId, -applyAmount, applyAmount, 0), "冻结金额");
        return snapshot(projectId, applicationId, "提交成功，已冻结 " + applyAmount);
    }

    /** 批准：只批一部分时把多冻结的钱退回可用，同时把申请单改成已批准。 */
    @Transactional
    public Map<String, Object> approve(int applicationId, int approveAmount) {
        Row row = load(applicationId);
        requireStatus(row, AppStatus.PENDING_L1);
        if (approveAmount <= 0 || approveAmount > row.applyAmount) {
            throw new IllegalArgumentException("批准金额必须在 1 到 " + row.applyAmount + " 之间");
        }
        int back = row.applyAmount - approveAmount;

        requireRows(updateMoney(row.projectId, back, -back, 0), "调整预算");
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, approve_amount = ?, reason = NULL "
                        + "WHERE application_id = ? AND status = ?",
                AppStatus.APPROVED.name(), approveAmount, applicationId, AppStatus.PENDING_L1.name()),
                "更新申请状态");
        return snapshot(row.projectId, applicationId, "批准成功，退回 " + back);
    }

    /** 拒绝：把冻结的钱全部退回可用，同时把申请单改成已拒绝。 */
    @Transactional
    public Map<String, Object> reject(int applicationId, String reason) {
        Row row = load(applicationId);
        requireStatus(row, AppStatus.PENDING_L1);
        requireReason(reason);

        requireRows(updateMoney(row.projectId, row.applyAmount, -row.applyAmount, 0), "释放冻结金额");
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, reason = ? "
                        + "WHERE application_id = ? AND status = ?",
                AppStatus.REJECTED.name(), reason, applicationId, AppStatus.PENDING_L1.name()),
                "更新申请状态");
        return snapshot(row.projectId, applicationId, "拒绝成功，已退回 " + row.applyAmount);
    }

    /** 取消：待审批退申请额，已批准退批准额；两条 SQL 同一事务。 */
    @Transactional
    public Map<String, Object> cancel(int applicationId, String reason) {
        Row row = load(applicationId);
        boolean pending = AppStatus.PENDING_L1.name().equals(row.status);
        boolean approved = AppStatus.APPROVED.name().equals(row.status);
        if (!pending && !approved) {
            throw new IllegalArgumentException("只有待审批或已批准的申请才能取消，当前=" + row.status);
        }
        requireReason(reason);
        int toRelease = approved ? row.approveAmount : row.applyAmount;

        requireRows(updateMoney(row.projectId, toRelease, -toRelease, 0), "释放冻结金额");
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, reason = ? "
                        + "WHERE application_id = ? AND status = ?",
                AppStatus.CANCELED.name(), reason, applicationId, row.status),
                "更新申请状态");
        return snapshot(row.projectId, applicationId, "取消成功，已退回 " + toRelease);
    }

    public List<Map<String, Object>> list() {
        return jdbcTemplate.query(APP_COLUMNS + "ORDER BY application_id", APP_ROW);
    }

    public Map<String, Object> get(int applicationId) {
        List<Map<String, Object>> rows =
                jdbcTemplate.query(APP_COLUMNS + "WHERE application_id = ?", APP_ROW, applicationId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("申请不存在：id=" + applicationId);
        }
        return rows.get(0);
    }

    public Map<String, Object> projectState(int projectId) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
                "SELECT project_id, project_available, project_frozen, project_used "
                        + "FROM project WHERE project_id = ?", PROJECT_ROW, projectId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("项目不存在：id=" + projectId);
        }
        return rows.get(0);
    }

    private Row load(int applicationId) {
        List<Row> rows = jdbcTemplate.query(
                "SELECT project_id, apply_amount, approve_amount, status FROM application "
                        + "WHERE application_id = ?",
                (rs, n) -> new Row(rs.getInt("project_id"), rs.getInt("apply_amount"),
                        rs.getInt("approve_amount"), rs.getString("status")),
                applicationId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("申请不存在：id=" + applicationId);
        }
        return rows.get(0);
    }

    private Integer availableOf(int projectId) {
        List<Integer> rows = jdbcTemplate.query(
                "SELECT project_available FROM project WHERE project_id = ?",
                (rs, n) -> rs.getInt(1), projectId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 一减一加（或三列）一次性完成，返回受影响行数。 */
    private int updateMoney(int projectId, int availableDelta, int frozenDelta, int usedDelta) {
        return jdbcTemplate.update(
                "UPDATE project SET project_available = project_available + ?, "
                        + "project_frozen = project_frozen + ?, "
                        + "project_used = project_used + ? WHERE project_id = ?",
                availableDelta, frozenDelta, usedDelta, projectId);
    }

    /** 任一条 SQL 没按预期命中，就抛运行时异常，让 @Transactional 整体回滚。 */
    private void requireRows(int rows, String what) {
        if (rows != 1) {
            throw new IllegalStateException(what + "失败：影响行数 " + rows + "，事务将回滚");
        }
    }

    private void requireStatus(Row row, AppStatus expected) {
        if (!expected.name().equals(row.status)) {
            throw new IllegalArgumentException(
                    "申请必须处于「" + expected.getName() + "」才能操作，当前=" + row.status);
        }
    }

    private void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("原因不能为空");
        }
    }

    private Map<String, Object> snapshot(int projectId, int applicationId, String message) {
        Map<String, Object> p = projectState(projectId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("message", message);
        out.put("applicationId", applicationId);
        out.put("available", p.get("available"));
        out.put("frozen", p.get("frozen"));
        out.put("used", p.get("used"));
        out.put("status", get(applicationId).get("status"));
        return out;
    }

    private static final class Row {
        final int projectId;
        final int applyAmount;
        final int approveAmount;
        final String status;

        Row(int projectId, int applyAmount, int approveAmount, String status) {
            this.projectId = projectId;
            this.applyAmount = applyAmount;
            this.approveAmount = approveAmount;
            this.status = status;
        }
    }
}

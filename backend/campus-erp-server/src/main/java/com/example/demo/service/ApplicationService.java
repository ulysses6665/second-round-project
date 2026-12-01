package com.example.demo.service;

import com.example.demo.entity.AppStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批业务：每一步都把「改项目金额」和「改申请状态」放在同一个事务里。
 *
 * 关键：这里必须用 JdbcTemplate，不能在方法里自己 dataSource.getConnection()。
 * JdbcTemplate 会通过 DataSourceUtils 取回 @Transactional 绑定到当前线程的
 * 那一条连接，两条 UPDATE 才算同一笔事务；自己拿连接会另开一条自动提交的连接。
 *
 * 两级审批（docs/05 E1）与结算（docs/02）：
 * - 提交时按「原始申请金额 > 500」定死审批路径 ONE_LEVEL / TWO_LEVEL，并选定
 *   一级（老师）、二级（财务）审批人写进申请单；以后各步只读这个路径，不重新判断。
 * - 一级批准可以减额，多占的钱当场退回；二级只确认或拒绝，不再改金额。
 * - 结算登记实际花费，结清冻结，没花完的退回可用，结束申请。
 */
@Service
public class ApplicationService {

    static final String ROUTE_ONE = "ONE_LEVEL";
    static final String ROUTE_TWO = "TWO_LEVEL";

    /** 原始申请金额「严格大于」这个数才需要二级审批；恰好等于不需要（docs/05 E1）。 */
    static final int TWO_LEVEL_THRESHOLD = 500;

    private static final String APP_COLUMNS =
            "SELECT application_id, project_id, member_id, purpose, apply_amount, approve_amount, "
                    + "settled_amount, status, reason, approval_route, l1_approver_id, l2_approver_id "
                    + "FROM application ";

    private static final RowMapper<Map<String, Object>> APP_ROW = (rs, n) -> {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("applicationId", rs.getInt("application_id"));
        m.put("projectId", rs.getInt("project_id"));
        m.put("memberId", rs.getInt("member_id"));
        m.put("purpose", rs.getString("purpose"));
        m.put("applyAmount", rs.getInt("apply_amount"));
        m.put("approveAmount", rs.getInt("approve_amount"));
        m.put("settledAmount", rs.getInt("settled_amount"));
        m.put("status", rs.getString("status"));
        m.put("reason", rs.getString("reason"));
        m.put("approvalRoute", rs.getString("approval_route"));
        m.put("l1ApproverId", rs.getObject("l1_approver_id"));
        m.put("l2ApproverId", rs.getObject("l2_approver_id"));
        return m;
    };

    private static final RowMapper<Map<String, Object>> PROJECT_ROW = (rs, n) -> {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("projectId", rs.getInt("project_id"));
        m.put("total", rs.getInt("project_total"));
        m.put("available", rs.getInt("project_available"));
        m.put("frozen", rs.getInt("project_frozen"));
        m.put("used", rs.getInt("project_used"));
        return m;
    };

    private final JdbcTemplate jdbcTemplate;

    public ApplicationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 在已存在的项目上新建并提交申请。 */
    @Transactional
    public Map<String, Object> submit(int projectId, int memberId, String purpose, int applyAmount,
                                      Integer requestedL1, Integer requestedL2) {
        return doSubmit(projectId, memberId, purpose, applyAmount, requestedL1, requestedL2);
    }

    /** 建一个新项目（编号交给数据库 AUTO_INCREMENT 分配）并立刻在它上面提交申请单。
     *  INSERT project、INSERT application、UPDATE project 三条 SQL 全在同一个 @Transactional 里；
     *  任何一步失败（例如总预算小于申请金额）整体回滚，不会留下一个没有申请单的空壳项目。 */
    @Transactional
    public Map<String, Object> submitOnNewProject(String projectName, int projectTotal,
                                                  int memberId, String purpose, int applyAmount,
                                                  Integer requestedL1, Integer requestedL2) {
        int projectId = insertProject(projectName, projectTotal);
        Map<String, Object> out = doSubmit(projectId, memberId, purpose, applyAmount,
                requestedL1, requestedL2);
        out.put("newProjectId", projectId);
        out.put("newProjectName", projectName.trim());
        out.put("message", "已自动创建项目 #" + projectId + "（编号由数据库自增分配，总预算 "
                + projectTotal + "），" + out.get("message"));
        return out;
    }

    /** 私有：只插一条新项目，返回自增出来的编号。调用方必须已经处在事务里。 */
    private int insertProject(String name, int total) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("新项目名称不能为空");
        }
        String projectName = name.trim();
        if (projectName.length() > 100) {
            throw new IllegalArgumentException("新项目名称不能超过 100 字");
        }
        if (total <= 0) {
            throw new IllegalArgumentException("新项目总预算必须大于 0");
        }
        // 新建时三个罐子：钱全放进「可用」，冻结 / 已用为 0，满足 total = available + frozen + used
        jdbcTemplate.update(
                "INSERT INTO project (project_name, project_total, project_available, project_frozen, project_used) "
                        + "VALUES (?, ?, ?, 0, 0)",
                projectName, total, total);
        // LAST_INSERT_ID() 是连接级的；事务内 JdbcTemplate 复用同一条连接，所以取得到
        List<Integer> ids = jdbcTemplate.query("SELECT LAST_INSERT_ID()", (rs, n) -> rs.getInt(1));
        if (ids.isEmpty()) {
            throw new IllegalStateException("创建项目后未取得自增编号");
        }
        return ids.get(0);
    }

    /** 私有：提交申请的共用主体，不带 @Transactional，由上面两个 public 方法在同一事务里调用。
     *  这样避免「同类自调用绕过 AOP 代理」导致注解失效的坑。 */
    private Map<String, Object> doSubmit(int projectId, int memberId, String purpose, int applyAmount,
                                         Integer requestedL1, Integer requestedL2) {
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
        requireMember(memberId);

        // 路径只看原始申请金额，且提交时定死（文档 E1：600 只批 400 仍走两级）。
        String route = applyAmount > TWO_LEVEL_THRESHOLD ? ROUTE_TWO : ROUTE_ONE;
        // 指定审批人时校验「角色对 / 非本人 / 两级不同人」；没指定就退回自动挑（按角色取编号最小的）。
        Integer l1 = resolveApprover("TEACHER", memberId, null, requestedL1);
        if (l1 == null) {
            throw new IllegalArgumentException(
                    "找不到合法的一级审批人（老师，且不能是申请人本人），提交失败，未冻结经费");
        }
        Integer l2 = null;
        if (ROUTE_TWO.equals(route)) {
            l2 = resolveApprover("FINANCE", memberId, l1, requestedL2);
            if (l2 == null) {
                throw new IllegalArgumentException(
                        "找不到合法的二级审批人（财务，须与一级不同人且非申请人本人），提交失败，未冻结经费");
            }
        }

        jdbcTemplate.update(
                "INSERT INTO application "
                        + "(project_id, member_id, purpose, apply_amount, approve_amount, settled_amount, "
                        + " status, reason, approval_route, l1_approver_id, l2_approver_id) "
                        + "VALUES (?, ?, ?, ?, 0, 0, ?, NULL, ?, ?, ?)",
                projectId, memberId, purpose, applyAmount, AppStatus.PENDING_L1.name(), route, l1, l2);

        // LAST_INSERT_ID() 是连接级的；事务内 JdbcTemplate 复用同一条连接，所以取得到
        List<Integer> ids = jdbcTemplate.query("SELECT LAST_INSERT_ID()", (rs, n) -> rs.getInt(1));
        if (ids.isEmpty()) {
            throw new IllegalStateException("插入申请单后未取得自增 id");
        }
        int applicationId = ids.get(0);

        requireRows(updateMoney(projectId, -applyAmount, applyAmount, 0), "冻结金额");
        return snapshot(projectId, applicationId,
                "提交成功，已冻结 " + applyAmount + "，路径 " + route
                        + "，一级审批人 #" + l1 + (l2 == null ? "" : "，二级审批人 #" + l2));
    }

    /** 一级批准：可减额，多占的钱当场退回；按提交时定死的路径决定下一步状态。 */
    @Transactional
    public Map<String, Object> approve(int applicationId, int approveAmount, int operatorId) {
        Row row = load(applicationId);
        requireStatus(row, AppStatus.PENDING_L1);
        requireL1Operator(row, operatorId);
        if (approveAmount <= 0 || approveAmount > row.applyAmount) {
            throw new IllegalArgumentException("批准金额必须在 1 到 " + row.applyAmount + " 之间");
        }
        int back = row.applyAmount - approveAmount;
        boolean needL2 = ROUTE_TWO.equals(row.route);
        String next = needL2 ? AppStatus.PENDING_L2.name() : AppStatus.APPROVED.name();

        requireRows(updateMoney(row.projectId, back, -back, 0), "调整预算");
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, approve_amount = ?, reason = NULL "
                        + "WHERE application_id = ? AND status = ?",
                next, approveAmount, applicationId, AppStatus.PENDING_L1.name()),
                "更新申请状态");
        return snapshot(row.projectId, applicationId,
                "一级批准 " + approveAmount + "，退回 " + back
                        + (needL2 ? "，进入待二级审批（经费不再变动）" : "，已批准，可结算"));
    }

    /** 二级确认：只改状态，不动经费（docs/05 E1「二级通过不改变经费」）。 */
    @Transactional
    public Map<String, Object> l2Approve(int applicationId, int operatorId) {
        Row row = load(applicationId);
        requireStatus(row, AppStatus.PENDING_L2);
        requireL2Operator(row, operatorId);
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, reason = NULL "
                        + "WHERE application_id = ? AND status = ?",
                AppStatus.APPROVED.name(), applicationId, AppStatus.PENDING_L2.name()),
                "更新申请状态");
        return snapshot(row.projectId, applicationId, "二级复核通过，经费不变，可结算");
    }

    /** 二级拒绝：释放剩余冻结（此时只剩批准金额），状态改已拒绝。 */
    @Transactional
    public Map<String, Object> l2Reject(int applicationId, String reason, int operatorId) {
        Row row = load(applicationId);
        requireStatus(row, AppStatus.PENDING_L2);
        requireL2Operator(row, operatorId);
        requireReason(reason);
        int release = row.approveAmount;

        requireRows(updateMoney(row.projectId, release, -release, 0), "释放冻结金额");
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, reason = ? "
                        + "WHERE application_id = ? AND status = ?",
                AppStatus.REJECTED.name(), reason, applicationId, AppStatus.PENDING_L2.name()),
                "更新申请状态");
        return snapshot(row.projectId, applicationId, "二级拒绝，已退回 " + release);
    }

    /** 结算：财务登记实际花费（0 ~ 批准金额），结清冻结、记已用、退回没花完的。 */
    @Transactional
    public Map<String, Object> settle(int applicationId, int actualAmount, int operatorId) {
        Row row = load(applicationId);
        requireStatus(row, AppStatus.APPROVED);
        requireFinanceOperator(row, operatorId);
        if (actualAmount < 0 || actualAmount > row.approveAmount) {
            throw new IllegalArgumentException("结算金额必须在 0 到 " + row.approveAmount + " 之间");
        }
        int back = row.approveAmount - actualAmount;

        // 冻结里正好是批准金额：全清掉；实花进已用；没花完的退回可用。
        requireRows(updateMoney(row.projectId, back, -row.approveAmount, actualAmount), "结清冻结金额");
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, settled_amount = ?, reason = NULL "
                        + "WHERE application_id = ? AND status = ?",
                AppStatus.SETTLED.name(), actualAmount, applicationId, AppStatus.APPROVED.name()),
                "更新申请状态");
        return snapshot(row.projectId, applicationId,
                "结算成功，实花 " + actualAmount + "，退回 " + back + "，申请结束");
    }

    /** 一级拒绝：把冻结的钱全部退回可用，申请单改成已拒绝。 */
    @Transactional
    public Map<String, Object> reject(int applicationId, String reason, int operatorId) {
        Row row = load(applicationId);
        requireStatus(row, AppStatus.PENDING_L1);
        requireL1Operator(row, operatorId);
        requireReason(reason);

        requireRows(updateMoney(row.projectId, row.applyAmount, -row.applyAmount, 0), "释放冻结金额");
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, reason = ? "
                        + "WHERE application_id = ? AND status = ?",
                AppStatus.REJECTED.name(), reason, applicationId, AppStatus.PENDING_L1.name()),
                "更新申请状态");
        return snapshot(row.projectId, applicationId, "拒绝成功，已退回 " + row.applyAmount);
    }

    /** 取消：待一级退申请额，待二级 / 已批准退批准额；已结算不能取消。 */
    @Transactional
    public Map<String, Object> cancel(int applicationId, String reason, int operatorId) {
        Row row = load(applicationId);
        if (operatorId != row.memberId) {
            throw new IllegalArgumentException("只有申请人本人才能取消，当前操作人 #" + operatorId);
        }
        int toRelease;
        if (AppStatus.PENDING_L1.name().equals(row.status)) {
            toRelease = row.applyAmount;
        } else if (AppStatus.PENDING_L2.name().equals(row.status)
                || AppStatus.APPROVED.name().equals(row.status)) {
            toRelease = row.approveAmount;
        } else {
            throw new IllegalArgumentException("只有待审批或已批准的申请才能取消，当前=" + row.status);
        }
        requireReason(reason);

        requireRows(updateMoney(row.projectId, toRelease, -toRelease, 0), "释放冻结金额");
        requireRows(jdbcTemplate.update(
                "UPDATE application SET status = ?, reason = ? "
                        + "WHERE application_id = ? AND status = ?",
                AppStatus.CANCELED.name(), reason, applicationId, row.status),
                "更新申请状态");
        return snapshot(row.projectId, applicationId, "取消成功，已退回 " + toRelease);
    }

    /** projectId 为空时列全部；带上则只列该项目的申请单（页面切换项目时用，避免串台）。 */
    public List<Map<String, Object>> list(Integer projectId) {
        if (projectId == null) {
            return jdbcTemplate.query(APP_COLUMNS + "ORDER BY application_id", APP_ROW);
        }
        return jdbcTemplate.query(APP_COLUMNS + "WHERE project_id = ? ORDER BY application_id",
                APP_ROW, projectId);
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
                "SELECT project_id, project_total, project_available, project_frozen, project_used "
                        + "FROM project WHERE project_id = ?", PROJECT_ROW, projectId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("项目不存在：id=" + projectId);
        }
        return rows.get(0);
    }

    private Row load(int applicationId) {
        List<Row> rows = jdbcTemplate.query(
                "SELECT project_id, member_id, apply_amount, approve_amount, status, "
                        + "approval_route, l1_approver_id, l2_approver_id FROM application "
                        + "WHERE application_id = ?",
                (rs, n) -> new Row(
                        rs.getInt("project_id"),
                        rs.getInt("member_id"),
                        rs.getInt("apply_amount"),
                        rs.getInt("approve_amount"),
                        rs.getString("status"),
                        rs.getString("approval_route"),
                        (Integer) rs.getObject("l1_approver_id"),
                        (Integer) rs.getObject("l2_approver_id")),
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

    private void requireMember(int memberId) {
        List<Integer> rows = jdbcTemplate.query(
                "SELECT member_id FROM member WHERE member_id = ?",
                (rs, n) -> rs.getInt(1), memberId);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("成员不存在：id=" + memberId);
        }
    }

    /** 找指定角色的审批人，排除申请人本人和（可选的）另一级审批人；没有返回 null。 */
    private Integer pickApprover(String role, int applicantId, Integer excludeId) {
        StringBuilder sql = new StringBuilder(
                "SELECT member_id FROM member WHERE member_role = ? AND member_id <> ? ");
        List<Object> args = new ArrayList<>();
        args.add(role);
        args.add(applicantId);
        if (excludeId != null) {
            sql.append("AND member_id <> ? ");
            args.add(excludeId);
        }
        sql.append("ORDER BY member_id LIMIT 1");
        List<Integer> ids = jdbcTemplate.query(sql.toString(), (rs, n) -> rs.getInt(1), args.toArray());
        return ids.isEmpty() ? null : ids.get(0);
    }

    /**
     * 指定审批人时校验「存在 + 角色匹配 + 非申请人本人 + 与另一级不同人」；
     * 未指定时退回 pickApprover 自动挑（按角色取编号最小的）。
     * 无论哪种，路径和审批人都在提交时写进申请单，后续步骤只读不重算（docs/05 E1）。
     */
    private Integer resolveApprover(String role, int applicantId, Integer excludeId, Integer requestedId) {
        if (requestedId == null) {
            return pickApprover(role, applicantId, excludeId);
        }
        if (requestedId == applicantId) {
            throw new IllegalArgumentException("审批人不能是申请人本人（#" + applicantId + "）");
        }
        if (excludeId != null && requestedId.equals(excludeId)) {
            throw new IllegalArgumentException("两级审批人不能是同一人（#" + requestedId + "）");
        }
        String actualRole = roleOf(requestedId);
        if (actualRole == null) {
            throw new IllegalArgumentException("指定的审批人不存在：#" + requestedId);
        }
        if (!role.equalsIgnoreCase(actualRole)) {
            throw new IllegalArgumentException(
                    "审批人角色不匹配：#" + requestedId + " 是 " + actualRole + "，需要 " + role);
        }
        return requestedId;
    }

    private String roleOf(int memberId) {
        List<String> rows = jdbcTemplate.query(
                "SELECT member_role FROM member WHERE member_id = ?",
                (rs, n) -> rs.getString(1), memberId);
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

    /** 不接登录，但用请求里的 operatorId 挡住「自己批自己」和「非指定审批人」。 */
    private void requireL1Operator(Row row, int operatorId) {
        if (operatorId == row.memberId) {
            throw new IllegalArgumentException("不能审批本人提交的申请");
        }
        if (row.l1ApproverId == null || operatorId != row.l1ApproverId) {
            throw new IllegalArgumentException(
                    "只有提交时指定的一级审批人才能操作（应=#" + row.l1ApproverId + "，实际=#" + operatorId + "）");
        }
    }

    private void requireL2Operator(Row row, int operatorId) {
        if (operatorId == row.memberId) {
            throw new IllegalArgumentException("不能审批本人提交的申请");
        }
        if (row.l1ApproverId != null && operatorId == row.l1ApproverId) {
            throw new IllegalArgumentException("两级审批人不能是同一人");
        }
        if (row.l2ApproverId == null || operatorId != row.l2ApproverId) {
            throw new IllegalArgumentException(
                    "只有提交时指定的二级审批人才能操作（应=#" + row.l2ApproverId + "，实际=#" + operatorId + "）");
        }
    }

    private void requireFinanceOperator(Row row, int operatorId) {
        if (operatorId == row.memberId) {
            throw new IllegalArgumentException("不能结算本人提交的申请");
        }
        if (!"FINANCE".equals(roleOf(operatorId))) {
            throw new IllegalArgumentException("只有财务角色才能结算（operatorId=#" + operatorId + "）");
        }
    }

    /** 每一步结束都核对总额守恒、三列非负；不满足就抛异常整体回滚。 */
    private void requireConservation(int projectId) {
        Map<String, Object> p = projectState(projectId);
        int total = (Integer) p.get("total");
        int available = (Integer) p.get("available");
        int frozen = (Integer) p.get("frozen");
        int used = (Integer) p.get("used");
        if (available < 0 || frozen < 0 || used < 0) {
            throw new IllegalStateException("经费出现负数，事务将回滚");
        }
        if (available + frozen + used != total) {
            throw new IllegalStateException(
                    "经费不守恒：可用+冻结+已用=" + (available + frozen + used) + "，应为 " + total + "，事务将回滚");
        }
    }

    private Map<String, Object> snapshot(int projectId, int applicationId, String message) {
        requireConservation(projectId);
        Map<String, Object> p = projectState(projectId);
        Map<String, Object> app = get(applicationId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("message", message);
        out.put("applicationId", applicationId);
        out.put("available", p.get("available"));
        out.put("frozen", p.get("frozen"));
        out.put("used", p.get("used"));
        out.put("status", app.get("status"));
        out.put("approvalRoute", app.get("approvalRoute"));
        out.put("settledAmount", app.get("settledAmount"));
        out.put("l1ApproverId", app.get("l1ApproverId"));
        out.put("l2ApproverId", app.get("l2ApproverId"));
        return out;
    }

    private static final class Row {
        final int projectId;
        final int memberId;
        final int applyAmount;
        final int approveAmount;
        final String status;
        final String route;
        final Integer l1ApproverId;
        final Integer l2ApproverId;

        Row(int projectId, int memberId, int applyAmount, int approveAmount, String status,
            String route, Integer l1ApproverId, Integer l2ApproverId) {
            this.projectId = projectId;
            this.memberId = memberId;
            this.applyAmount = applyAmount;
            this.approveAmount = approveAmount;
            this.status = status;
            this.route = route;
            this.l1ApproverId = l1ApproverId;
            this.l2ApproverId = l2ApproverId;
        }
    }
}

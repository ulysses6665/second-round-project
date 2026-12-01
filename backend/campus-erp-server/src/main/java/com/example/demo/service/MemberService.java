package com.example.demo.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 成员管理：演示页可以自己添加成员（角色）并用新成员提交申请。
 *
 * 角色只允许 member 表既有的三种：MEMBER / TEACHER / FINANCE。
 * 两级审批（docs/05 E1）依赖 TEACHER / FINANCE 这两个固定值，
 * 所以不接受自定义角色名，否则提交申请时找不到合法审批路径。
 *
 * 插入 member 与插入 project_member 两条 SQL 放在同一个 @Transactional 里，
 * 用 JdbcTemplate 复用事务绑定的连接；任一步失败整体回滚。
 */
@Service
public class MemberService {

    private static final RowMapper<Map<String, Object>> MEMBER_ROW = (rs, n) -> {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("memberId", rs.getInt("member_id"));
        m.put("name", rs.getString("member_name"));
        m.put("role", rs.getString("member_role"));
        m.put("studentId", rs.getString("member_student_id"));
        m.put("gender", rs.getString("member_gender"));
        m.put("college", rs.getString("member_college"));
        return m;
    };

    private final JdbcTemplate jdbcTemplate;

    public MemberService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> list() {
        return jdbcTemplate.query(
                "SELECT member_id, member_name, member_role, member_student_id, member_gender, member_college "
                        + "FROM member ORDER BY member_id", MEMBER_ROW);
    }

    /** 新增成员：角色规范化为大写并限定三种；学号可选且不得重复；加入指定项目编号。 */
    @Transactional
    public Map<String, Object> add(int projectId, String name, String role,
                                   String studentId, String gender, String college) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("成员姓名不能为空");
        }
        // 先确认项目存在。否则下面那条 INSERT 会撞外键，报一长串 SQL 错误；
        // 这里提前给中文提示，走 400 业务校验，且不会插入任何数据。
        Integer existsProject = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM project WHERE project_id = ?", Integer.class, projectId);
        if (existsProject == null || existsProject == 0) {
            throw new IllegalArgumentException(
                    "项目编号 " + projectId + " 不存在，请在页面上换一个有效的项目编号（新成员未添加）");
        }
        String memberName = name.trim();
        if (memberName.length() > 50) {
            throw new IllegalArgumentException("成员姓名不能超过 50 字");
        }

        String normalized = role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
        if (!"MEMBER".equals(normalized) && !"TEACHER".equals(normalized) && !"FINANCE".equals(normalized)) {
            throw new IllegalArgumentException(
                    "角色只能是 MEMBER / TEACHER / FINANCE（成员 / 老师 / 财务），实际=" + role);
        }

        // member_student_id 有 UNIQUE 约束；留空写 NULL（MySQL 允许多个 NULL）。
        String sid = studentId == null ? "" : studentId.trim();
        if (sid.length() > 20) {
            throw new IllegalArgumentException("学号不能超过 20 字");
        }
        if (!sid.isEmpty()) {
            Integer exists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM member WHERE member_student_id = ?", Integer.class, sid);
            if (exists != null && exists > 0) {
                throw new IllegalArgumentException("学号已存在：" + sid);
            }
        } else {
            sid = null;
        }
        String g = gender == null || gender.isBlank() ? null : gender.trim();
        String c = college == null || college.isBlank() ? null : college.trim();

        jdbcTemplate.update(
                "INSERT INTO member (member_name, member_gender, member_college, member_student_id, member_role) "
                        + "VALUES (?, ?, ?, ?, ?)",
                memberName, g, c, sid, normalized);

        List<Integer> ids = jdbcTemplate.query("SELECT LAST_INSERT_ID()", (rs, n) -> rs.getInt(1));
        if (ids.isEmpty()) {
            throw new IllegalStateException("插入成员后未取得自增 id");
        }
        int memberId = ids.get(0);

        // 新成员加入当前选中的项目；与上面的 INSERT 在同一事务。
        jdbcTemplate.update("INSERT INTO project_member (project_id, member_id) VALUES (?, ?)",
                projectId, memberId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("message", "已添加成员 #" + memberId + " " + memberName + "（" + normalized
                + "），加入项目 " + projectId);
        out.put("memberId", memberId);
        return out;
    }
}

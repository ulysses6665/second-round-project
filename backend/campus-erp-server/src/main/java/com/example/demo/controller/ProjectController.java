package com.example.demo.controller;

import com.example.demo.dao.ProjectDao;
import com.example.demo.entity.Project;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class ProjectController {

    private final DataSource dataSource;
    // ProjectDao 没有加 @Repository，不会被 Spring 扫描成 Bean，所以直接 new
    private final ProjectDao projectDao = new ProjectDao();
    // 只给「列出全部项目」这个辅助接口用；单项目查询仍保留上面教学版的 JDBC 写法
    private final JdbcTemplate jdbcTemplate;

    // 构造器注入：application-dev.yaml 里配了 spring.datasource，Spring 会自动配好 DataSource 与 JdbcTemplate
    public ProjectController(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 列出全部项目及三个罐子。页面靠它知道哪些编号真实存在，也能自动挑一个有效编号。 */
    @GetMapping("/projects")
    public List<Map<String, Object>> listProjects() {
        return jdbcTemplate.query(
                "SELECT project_id, project_name, project_total, project_available, project_frozen, project_used "
                        + "FROM project ORDER BY project_id",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getInt("project_id"));
                    m.put("name", rs.getString("project_name"));
                    m.put("total", rs.getInt("project_total"));
                    m.put("available", rs.getInt("project_available"));
                    m.put("frozen", rs.getInt("project_frozen"));
                    m.put("used", rs.getInt("project_used"));
                    return m;
                });
    }

    // context-path 是 /api，所以完整地址是 http://localhost:8080/api/projects/1
    @GetMapping("/projects/{id}")
    public Project getProject(@PathVariable int id) throws SQLException {
        // try-with-resources：用完把连接还给连接池，别漏关
        try (Connection conn = dataSource.getConnection()) {
            // 教程里写死 findById(conn, 1)；这里用路径变量，/projects/2 也能查
            return projectDao.findById(conn, id);
        }
    }
}

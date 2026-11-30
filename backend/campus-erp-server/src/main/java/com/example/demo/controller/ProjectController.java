package com.example.demo.controller;

import com.example.demo.dao.ProjectDao;
import com.example.demo.entity.Project;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

@RestController
public class ProjectController {

    private final DataSource dataSource;
    // ProjectDao 没有加 @Repository，不会被 Spring 扫描成 Bean，所以直接 new
    private final ProjectDao projectDao = new ProjectDao();

    // 构造器注入：application-dev.yaml 里配了 spring.datasource，Spring 会自动配好 DataSource
    public ProjectController(DataSource dataSource) {
        this.dataSource = dataSource;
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

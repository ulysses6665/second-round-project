package com.example.demo.controller;

import com.example.demo.service.ApplicationService;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 审批接口。context-path 是 /api，所以完整地址形如
 * http://localhost:8080/api/applications/1/approve
 */
@RestController
@RequestMapping("/applications")
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<?> list() {
        return run(service::list);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable int id) {
        return run(() -> service.get(id));
    }

    /** 新建并提交申请：POST /api/applications?projectId=1&memberId=1&purpose=传感器采购&amount=600 */
    @PostMapping
    public ResponseEntity<?> submit(@RequestParam int projectId,
                                    @RequestParam(defaultValue = "1") int memberId,
                                    @RequestParam String purpose,
                                    @RequestParam int amount) {
        return run(() -> service.submit(projectId, memberId, purpose, amount));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<?> approve(@PathVariable int id,
                                     @RequestParam(defaultValue = "0") int amount) {
        return run(() -> service.approve(id, amount));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<?> reject(@PathVariable int id,
                                    @RequestParam(defaultValue = "") String reason) {
        return run(() -> service.reject(id, reason));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancel(@PathVariable int id,
                                    @RequestParam(defaultValue = "") String reason) {
        return run(() -> service.cancel(id, reason));
    }

    /** 业务校验失败给 400；数据库异常给 500，并说明事务已回滚。 */
    private <T> ResponseEntity<?> run(Supplier<T> action) {
        try {
            return ResponseEntity.ok(action.get());
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(error(e.getMessage()));
        } catch (DataAccessException e) {
            return ResponseEntity.status(500)
                    .body(error("数据库操作失败，事务已回滚：" + e.getMessage()));
        }
    }

    private Map<String, Object> error(String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("message", message);
        return m;
    }
}

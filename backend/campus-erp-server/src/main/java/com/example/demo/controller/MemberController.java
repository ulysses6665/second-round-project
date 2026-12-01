package com.example.demo.controller;

import com.example.demo.service.MemberService;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 成员接口：GET /api/members 列出成员，POST /api/members 新增成员。
 *
 * 这是本地演示用的管理入口，不接登录体系；角色与审批人规则仍由
 * ApplicationService 在提交/审批时校验。
 */
@RestController
@RequestMapping("/members")
public class MemberController {

    private final MemberService service;

    public MemberController(MemberService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<?> list() {
        return run(service::list);
    }

    /** POST /api/members?projectId=1&name=小张&role=TEACHER&studentId=T0002
     *  projectId 为要加入的项目编号，缺省 1；项目不存在时返回 400 与中文提示。 */
    @PostMapping
    public ResponseEntity<?> add(@RequestParam(defaultValue = "1") int projectId,
                                 @RequestParam String name,
                                 @RequestParam(defaultValue = "MEMBER") String role,
                                 @RequestParam(defaultValue = "") String studentId,
                                 @RequestParam(defaultValue = "") String gender,
                                 @RequestParam(defaultValue = "") String college) {
        return run(() -> service.add(projectId, name, role, studentId, gender, college));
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

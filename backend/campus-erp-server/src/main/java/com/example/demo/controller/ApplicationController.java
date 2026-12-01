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
 *
 * operatorId 是本地演示用的「操作人」，不接登录体系；Service 用它挡住
 * 「自己批自己」「两级同一人」「非指定审批人」。演示页会自动填正确的人。
 * 默认值为 seed 里的成员：1 小林(申请人)、2 王老师(一级)、3 李财务(二级/财务)。
 */
@RestController
@RequestMapping("/applications")
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<?> list(@RequestParam(required = false) Integer projectId) {
        return run(() -> service.list(projectId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable int id) {
        return run(() -> service.get(id));
    }

    /** 新建并提交申请：POST /api/applications?projectId=1&memberId=1&purpose=传感器采购&amount=600
     *  可选 l1ApproverId / l2ApproverId 指定审批人（须角色匹配、非本人、两级不同人）。 */
    @PostMapping
    public ResponseEntity<?> submit(@RequestParam int projectId,
                                    @RequestParam(defaultValue = "1") int memberId,
                                    @RequestParam String purpose,
                                    @RequestParam int amount,
                                    @RequestParam(required = false) Integer l1ApproverId,
                                    @RequestParam(required = false) Integer l2ApproverId) {
        return run(() -> service.submit(projectId, memberId, purpose, amount,
                l1ApproverId, l2ApproverId));
    }

    /** 建一个新项目（编号由数据库自增分配）并立刻在它上面提交申请单，两步在同一事务。
     *  POST /api/applications/new-project?projectName=新项目&projectTotal=1000
     *       &memberId=1&purpose=传感器采购&amount=600
     *  返回的 newProjectId 即新分配的项目序列，页面会自动切到它。 */
    @PostMapping("/new-project")
    public ResponseEntity<?> submitOnNewProject(
            @RequestParam(defaultValue = "新项目") String projectName,
            @RequestParam(defaultValue = "1000") int projectTotal,
            @RequestParam(defaultValue = "1") int memberId,
            @RequestParam String purpose,
            @RequestParam int amount,
            @RequestParam(required = false) Integer l1ApproverId,
            @RequestParam(required = false) Integer l2ApproverId) {
        return run(() -> service.submitOnNewProject(projectName, projectTotal, memberId,
                purpose, amount, l1ApproverId, l2ApproverId));
    }

    /** 一级批准：可减额；大额单子会进入 PENDING_L2 等待财务复核。 */
    @PostMapping("/{id}/approve")
    public ResponseEntity<?> approve(@PathVariable int id,
                                     @RequestParam(defaultValue = "0") int amount,
                                     @RequestParam(defaultValue = "2") int operatorId) {
        return run(() -> service.approve(id, amount, operatorId));
    }

    /** 二级确认：只改状态、不动经费。 */
    @PostMapping("/{id}/l2approve")
    public ResponseEntity<?> l2approve(@PathVariable int id,
                                       @RequestParam(defaultValue = "3") int operatorId) {
        return run(() -> service.l2Approve(id, operatorId));
    }

    /** 二级拒绝：释放剩余冻结。 */
    @PostMapping("/{id}/l2reject")
    public ResponseEntity<?> l2reject(@PathVariable int id,
                                      @RequestParam(defaultValue = "") String reason,
                                      @RequestParam(defaultValue = "3") int operatorId) {
        return run(() -> service.l2Reject(id, reason, operatorId));
    }

    /** 结算：登记实际花费 0 ~ 批准金额，结清冻结并结束申请。 */
    @PostMapping("/{id}/settle")
    public ResponseEntity<?> settle(@PathVariable int id,
                                    @RequestParam(defaultValue = "0") int amount,
                                    @RequestParam(defaultValue = "3") int operatorId) {
        return run(() -> service.settle(id, amount, operatorId));
    }

    /** 一级拒绝：释放全部冻结。 */
    @PostMapping("/{id}/reject")
    public ResponseEntity<?> reject(@PathVariable int id,
                                    @RequestParam(defaultValue = "") String reason,
                                    @RequestParam(defaultValue = "2") int operatorId) {
        return run(() -> service.reject(id, reason, operatorId));
    }

    /** 取消：只有申请人本人可以操作。 */
    @PostMapping("/{id}/cancel")
    public ResponseEntity<?> cancel(@PathVariable int id,
                                    @RequestParam(defaultValue = "") String reason,
                                    @RequestParam(defaultValue = "1") int operatorId) {
        return run(() -> service.cancel(id, reason, operatorId));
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

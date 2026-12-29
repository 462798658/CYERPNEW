package com.chainpos.mustorder;

import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MustOrderController {
    private final MustOrderService service;

    public MustOrderController(MustOrderService service) {
        this.service = service;
    }

    @GetMapping("/must-order-plans")
    @RequirePerm("basic:mustorder:list")
    public Result<Map<String, Object>> list(@RequestParam Map<String, String> query) {
        return Result.ok(service.list(new LinkedHashMap<>(query)));
    }

    /** 活动渠道与点餐模式字典（供前端渲染勾选项） */
    @GetMapping("/must-order-plans/channels")
    public Result<List<Map<String, Object>>> channels() {
        return Result.ok(service.channels());
    }

    /** 桌台区域下拉 */
    @GetMapping("/must-order-plans/table-areas")
    @RequirePerm("basic:mustorder:list")
    public Result<List<Map<String, Object>>> tableAreas(@RequestParam Map<String, String> query) {
        return Result.ok(service.tableAreas(new LinkedHashMap<>(query)));
    }

    /** 选择菜品弹窗数据源 */
    @GetMapping("/must-order-plans/dish-options")
    @RequirePerm("basic:mustorder:list")
    public Result<Map<String, Object>> dishOptions(@RequestParam Map<String, String> query) {
        return Result.ok(service.dishOptions(new LinkedHashMap<>(query)));
    }

    @GetMapping("/must-order-plans/{id}")
    @RequirePerm("basic:mustorder:list")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(service.detail(id));
    }

    @PostMapping("/must-order-plans")
    @RequirePerm("basic:mustorder:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PutMapping("/must-order-plans/{id}")
    @RequirePerm("basic:mustorder:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/must-order-plans/{id}/status")
    @RequirePerm("basic:mustorder:status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer status = body.get("status") == null ? null : Integer.valueOf(String.valueOf(body.get("status")));
        return Result.ok(service.updateStatus(id, status));
    }

    @DeleteMapping("/must-order-plans/batch")
    @RequirePerm("basic:mustorder:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        List<Object> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) ids.addAll(list);
        return Result.ok(service.batchDelete(ids));
    }

    @DeleteMapping("/must-order-plans/{id}")
    @RequirePerm("basic:mustorder:delete")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }
}

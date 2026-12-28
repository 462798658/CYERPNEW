package com.chainpos.spec;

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
@RequestMapping("/api/specs")
public class SpecController {
    private final SpecService service;

    public SpecController(SpecService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePerm("basic:spec:list")
    public Result<Map<String, Object>> list(@RequestParam Map<String, String> query) {
        return Result.ok(service.list(new LinkedHashMap<>(query)));
    }

    /** 业务下拉（菜品多规格选择），仅返回启用规格 */
    @GetMapping("/options")
    public Result<List<Map<String, Object>>> options(@RequestParam Map<String, String> query) {
        return Result.ok(service.options(new LinkedHashMap<>(query)));
    }

    @GetMapping("/next-sort")
    @RequirePerm("basic:spec:list")
    public Result<Map<String, Object>> nextSort(@RequestParam Map<String, String> query) {
        return Result.ok(service.nextSort(new LinkedHashMap<>(query)));
    }

    @PostMapping
    @RequirePerm("basic:spec:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PutMapping("/{id}")
    @RequirePerm("basic:spec:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/{id}/status")
    @RequirePerm("basic:spec:status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer status = body.get("status") == null ? null : Integer.valueOf(String.valueOf(body.get("status")));
        return Result.ok(service.updateStatus(id, status));
    }

    @DeleteMapping("/batch")
    @RequirePerm("basic:spec:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        List<Object> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) ids.addAll(list);
        return Result.ok(service.batchDelete(ids));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("basic:spec:delete")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }
}

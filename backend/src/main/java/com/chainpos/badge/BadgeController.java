package com.chainpos.badge;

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
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dish-badges")
public class BadgeController {
    private final BadgeService service;

    public BadgeController(BadgeService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePerm("basic:badge:list")
    public Result<Map<String, Object>> list(@RequestParam Map<String, String> query) {
        return Result.ok(service.list(new LinkedHashMap<>(query)));
    }

    /** 业务下拉（菜品资料 / 点单端），仅返回启用角标 */
    @GetMapping("/options")
    public Result<List<Map<String, Object>>> options(@RequestParam Map<String, String> query) {
        return Result.ok(service.options(new LinkedHashMap<>(query)));
    }

    @PostMapping
    @RequirePerm("basic:badge:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PostMapping("/image")
    @RequirePerm("basic:badge:update")
    public Result<Map<String, Object>> uploadImage(@RequestParam("file") MultipartFile file) {
        return Result.ok(service.uploadImage(file));
    }

    /** 可选菜品（选择菜品弹窗数据源） */
    @GetMapping("/dish-options")
    @RequirePerm("basic:badge:relate")
    public Result<Map<String, Object>> dishOptions(@RequestParam Map<String, String> query) {
        return Result.ok(service.dishOptions(new LinkedHashMap<>(query)));
    }

    @GetMapping("/{id}/dishes")
    @RequirePerm("basic:badge:relate")
    public Result<Map<String, Object>> linkedDishes(@PathVariable Long id, @RequestParam Map<String, String> query) {
        return Result.ok(service.linkedDishes(id, new LinkedHashMap<>(query)));
    }

    @PutMapping("/{id}/dishes")
    @RequirePerm("basic:badge:relate")
    public Result<Map<String, Object>> saveDishes(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        List<Object> ids = new ArrayList<>();
        if (body.get("dishIds") instanceof List<?> list) ids.addAll(list);
        return Result.ok(service.saveDishes(id, ids));
    }

    @PutMapping("/{id}")
    @RequirePerm("basic:badge:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/{id}/status")
    @RequirePerm("basic:badge:status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer status = body.get("status") == null ? null : Integer.valueOf(String.valueOf(body.get("status")));
        return Result.ok(service.updateStatus(id, status));
    }

    @DeleteMapping("/batch")
    @RequirePerm("basic:badge:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        List<Object> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) ids.addAll(list);
        return Result.ok(service.batchDelete(ids));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("basic:badge:delete")
    public Result<Void> delete(@PathVariable Long id,
                               @RequestParam(required = false, defaultValue = "false") boolean force) {
        service.delete(id, force);
        return Result.ok();
    }
}

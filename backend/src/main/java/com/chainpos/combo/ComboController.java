package com.chainpos.combo;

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
@RequestMapping("/api/combos")
public class ComboController {
    private final ComboService service;

    public ComboController(ComboService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePerm("basic:combo:list")
    public Result<Map<String, Object>> list(@RequestParam Map<String, String> query) {
        return Result.ok(service.list(new LinkedHashMap<>(query)));
    }

    @GetMapping("/options")
    @RequirePerm("basic:combo:list")
    public Result<Map<String, Object>> options() {
        return Result.ok(service.options());
    }

    @GetMapping("/dish-search")
    @RequirePerm("basic:combo:list")
    public Result<Map<String, Object>> dishSearch(@RequestParam Map<String, String> query) {
        return Result.ok(service.dishSearch(new LinkedHashMap<>(query)));
    }

    @GetMapping("/{id}")
    @RequirePerm("basic:combo:list")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(service.detail(id));
    }

    @PostMapping
    @RequirePerm("basic:combo:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PutMapping("/{id}")
    @RequirePerm("basic:combo:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/{id}/status")
    @RequirePerm("basic:combo:status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer status = body.get("status") == null ? null : Integer.valueOf(String.valueOf(body.get("status")));
        return Result.ok(service.updateStatus(id, status));
    }

    @DeleteMapping("/batch")
    @RequirePerm("basic:combo:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        List<Object> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) ids.addAll(list);
        return Result.ok(service.batchDelete(ids));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("basic:combo:delete")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }

    @PostMapping("/image")
    @RequirePerm("basic:combo:image")
    public Result<Map<String, Object>> uploadImage(@RequestParam("file") MultipartFile file,
                                                    @RequestParam(required = false) String type) {
        return Result.ok(service.uploadImage(file, type));
    }
}

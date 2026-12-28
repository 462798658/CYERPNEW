package com.chainpos.crud;

import com.chainpos.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/crud")
public class CrudController {
    private final CrudService service;

    public CrudController(CrudService service) {
        this.service = service;
    }

    @GetMapping("/{table}/meta")
    public Result<Map<String, Object>> meta(@PathVariable String table) {
        return Result.ok(service.meta(table));
    }

    @GetMapping("/{table}/page")
    public Result<Map<String, Object>> page(@PathVariable String table, HttpServletRequest request) {
        Map<String, String> params = new HashMap<>();
        request.getParameterMap().forEach((k, v) -> params.put(k, v.length == 0 ? "" : v[0]));
        return Result.ok(service.page(table, params));
    }

    @GetMapping("/{table}/options")
    public Result<List<Map<String, Object>>> options(@PathVariable String table) {
        return Result.ok(service.options(table));
    }

    @GetMapping("/{table}/{id}")
    public Result<Map<String, Object>> detail(@PathVariable String table, @PathVariable Long id) {
        return Result.ok(service.detail(table, id));
    }

    @PostMapping("/{table}")
    public Result<Map<String, Object>> create(@PathVariable String table, @RequestBody Map<String, Object> body) {
        return Result.ok(service.create(table, body));
    }

    @PutMapping("/{table}/{id}")
    public Result<Map<String, Object>> update(@PathVariable String table, @PathVariable Long id,
                                              @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(table, id, body));
    }

    @DeleteMapping("/{table}/{id}")
    public Result<Void> delete(@PathVariable String table, @PathVariable Long id) {
        service.delete(table, id);
        return Result.ok();
    }
}

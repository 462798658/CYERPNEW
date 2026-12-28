package com.chainpos.area;

import com.chainpos.common.Result;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.RequirePerm;
import com.chainpos.table.StoreTableService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/store-areas")
public class StoreAreaController {
    private final StoreAreaService service;
    private final StoreTableService tableService;

    public StoreAreaController(StoreAreaService service, StoreTableService tableService) {
        this.service = service;
        this.tableService = tableService;
    }

    @GetMapping("/tree")
    @RequirePerm("basic:table:list")
    public Result<List<Map<String, Object>>> tree(@RequestParam(required = false) Long storeId) {
        return Result.ok(tableService.areaTree(storeId));
    }

    @GetMapping
    @RequirePerm("basic:area:list")
    public Result<Map<String, Object>> page(@RequestParam(required = false) Long storeId,
                                            @RequestParam(required = false) Integer status,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String sortField,
                                            @RequestParam(required = false) String sortOrder,
                                            @RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(service.page(storeId, status, keyword, sortField, sortOrder, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @RequirePerm("basic:area:list")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(service.detail(id));
    }

    @PostMapping
    @RequirePerm("basic:area:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PutMapping("/{id}")
    @RequirePerm("basic:area:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/{id}/status")
    @RequirePerm("basic:area:status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        service.updateStatus(id, body.get("status") == null ? null : SqlUtil.intOf(body.get("status"), 1));
        return Result.ok();
    }

    @DeleteMapping("/batch")
    @RequirePerm("basic:area:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        List<Long> ids = new java.util.ArrayList<>();
        if (body.get("ids") instanceof List<?> list) {
            for (Object o : list) {
                long id = SqlUtil.longOf(o);
                if (id > 0) ids.add(id);
            }
        }
        return Result.ok(service.batchDelete(ids));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("basic:area:delete")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }
}

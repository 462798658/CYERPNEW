package com.chainpos.table;

import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/table-types")
public class TableTypeController {
    private final StoreTableService service;

    public TableTypeController(StoreTableService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePerm("basic:table:list")
    public Result<List<Map<String, Object>>> list() {
        return Result.ok(service.tableTypes());
    }

    @PostMapping
    @RequirePerm("basic:table:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.createTableType(body));
    }
}

package com.chainpos.inventory;

import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {
    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping("/bills/page")
    @RequirePerm("inventory:bill:purchase")
    public Result<Map<String, Object>> page(@RequestParam(required = false) Integer billType,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.billPage(billType, keyword, pageNum, pageSize));
    }

    @PostMapping("/bills")
    @RequirePerm("inventory:bill:purchase")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.createBill(body));
    }

    @PostMapping("/bills/{id}/audit")
    @RequirePerm("inventory:bill:audit")
    public Result<Map<String, Object>> audit(@PathVariable Long id) {
        return Result.ok(service.audit(id));
    }

    @GetMapping("/alerts")
    public Result<List<Map<String, Object>>> alerts() {
        return Result.ok(service.alerts());
    }
}

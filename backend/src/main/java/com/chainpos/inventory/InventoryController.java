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
    public Result<Map<String, Object>> bills(@RequestParam(required = false) Integer billType,
                                             @RequestParam(required = false) Integer status,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String start,
                                             @RequestParam(required = false) String end,
                                             @RequestParam(required = false) Long storeId,
                                             @RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.bills(billType, status, keyword, start, end, storeId, pageNum, pageSize));
    }

    @GetMapping("/bills/{id}")
    @RequirePerm("inventory:bill:purchase")
    public Result<Map<String, Object>> bill(@PathVariable Long id) {
        return Result.ok(service.billDetail(id));
    }

    @PostMapping("/bills")
    @RequirePerm("inventory:bill:purchase")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.createBill(body));
    }

    @PostMapping("/bills/{id}/audit")
    @RequirePerm("inventory:bill:audit")
    public Result<Void> audit(@PathVariable Long id) {
        service.audit(id);
        return Result.ok();
    }

    @GetMapping("/alerts")
    public Result<List<Map<String, Object>>> alerts(@RequestParam(required = false) Long storeId) {
        return Result.ok(service.alerts(storeId));
    }
}

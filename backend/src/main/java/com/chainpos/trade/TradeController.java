package com.chainpos.trade;

import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trade")
public class TradeController {
    private final TradeService service;

    public TradeController(TradeService service) {
        this.service = service;
    }

    @GetMapping("/table-board")
    @RequirePerm("trade:pos:table")
    public Result<List<Map<String, Object>>> tableBoard(@RequestParam(required = false) Long storeId) {
        return Result.ok(service.tableBoard(storeId));
    }

    @GetMapping("/menu")
    @RequirePerm("trade:pos:order")
    public Result<Map<String, Object>> menu(@RequestParam(required = false) Long storeId) {
        return Result.ok(service.storeMenu(storeId));
    }

    @PostMapping("/tables/{id}/open")
    @RequirePerm("trade:pos:table")
    public Result<Map<String, Object>> open(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        return Result.ok(service.openTable(id, body == null ? Map.of() : body));
    }

    @PostMapping("/orders")
    @RequirePerm("trade:pos:order")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.createOrder(body));
    }

    @PostMapping("/orders/{id}/items")
    @RequirePerm("trade:pos:order")
    public Result<Map<String, Object>> addItems(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.addItems(id, body));
    }

    @PostMapping("/orders/{id}/member")
    @RequirePerm("trade:pos:order")
    public Result<Map<String, Object>> bindMember(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.bindMember(id, com.chainpos.common.SqlUtil.longOf(body.get("memberId"))));
    }

    @PostMapping("/orders/{id}/return")
    @RequirePerm("trade:pos:order")
    public Result<Map<String, Object>> returnDish(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.returnDish(id, body));
    }

    @GetMapping("/orders/page")
    @RequirePerm("trade:order:list")
    public Result<Map<String, Object>> orders(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Integer status,
                                              @RequestParam(required = false) String dateStart,
                                              @RequestParam(required = false) String dateEnd,
                                              @RequestParam(required = false) Long storeId,
                                              @RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.orderPage(keyword, status, dateStart, dateEnd, storeId, pageNum, pageSize));
    }

    @GetMapping("/orders/{id}")
    @RequirePerm("trade:order:list")
    public Result<Map<String, Object>> order(@PathVariable Long id) {
        return Result.ok(service.orderView(id));
    }

    @PostMapping("/orders/{id}/checkout")
    @RequirePerm("trade:pos:checkout")
    public Result<Map<String, Object>> checkout(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.checkout(id, body));
    }

    @PostMapping("/orders/{id}/refund")
    @RequirePerm("trade:order:refund-apply")
    public Result<Map<String, Object>> refund(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.refund(id, body));
    }

    @PostMapping("/orders/{id}/reverse")
    @RequirePerm("trade:order:reverse-apply")
    public Result<Map<String, Object>> reverse(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        return Result.ok(service.reverse(id, body == null ? Map.of() : body));
    }

    @GetMapping("/shifts/current")
    @RequirePerm("trade:shift:list")
    public Result<Map<String, Object>> currentShift(@RequestParam(required = false) Long storeId) {
        return Result.ok(service.shiftCurrent(storeId));
    }

    @PostMapping("/shifts/open")
    @RequirePerm("trade:shift:list")
    public Result<Map<String, Object>> openShift(@RequestBody Map<String, Object> body) {
        return Result.ok(service.shiftOpen(body));
    }

    @PostMapping("/shifts/{id}/close")
    @RequirePerm("trade:shift:list")
    public Result<Map<String, Object>> closeShift(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.shiftClose(id, body));
    }

    @GetMapping("/shifts/page")
    @RequirePerm("trade:shift:list")
    public Result<Map<String, Object>> shifts(@RequestParam(required = false) Long storeId,
                                              @RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.shiftPage(storeId, pageNum, pageSize));
    }

    @GetMapping("/day-close/page")
    @RequirePerm("trade:dayclose:view")
    public Result<Map<String, Object>> dayClosePage(@RequestParam(required = false) Long storeId,
                                                    @RequestParam(required = false) String businessDate,
                                                    @RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.dayClosePage(storeId, businessDate, pageNum, pageSize));
    }

    @PostMapping("/day-close/generate")
    @RequirePerm("trade:dayclose:view")
    public Result<Map<String, Object>> generate(@RequestBody(required = false) Map<String, Object> body) {
        return Result.ok(service.generateDayClose(body == null ? Map.of() : body));
    }

    @PostMapping("/day-close/{id}/{action}")
    @RequirePerm("trade:dayclose:lock")
    public Result<Void> dayCloseAction(@PathVariable Long id, @PathVariable String action) {
        service.dayCloseAction(id, action);
        return Result.ok();
    }
}

package com.chainpos.o2o;

import com.chainpos.common.Result;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/o2o")
public class O2oController {
    private final O2oService service;

    public O2oController(O2oService service) {
        this.service = service;
    }

    @GetMapping("/orders/page")
    @RequirePerm("o2o:order:list")
    public Result<Map<String, Object>> orders(@RequestParam(required = false) Integer status,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Long storeId,
                                              @RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.orders(status, keyword, storeId, pageNum, pageSize));
    }

    @PostMapping("/orders/{id}/accept")
    @RequirePerm("o2o:order:accept")
    public Result<Void> accept(@PathVariable Long id) {
        service.accept(id);
        return Result.ok();
    }

    @PostMapping("/orders/{id}/reject")
    @RequirePerm("o2o:order:accept")
    public Result<Void> reject(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        service.reject(id, body == null ? "" : SqlUtil.str(body.get("reason")));
        return Result.ok();
    }

    @PostMapping("/orders/{id}/finish")
    @RequirePerm("o2o:order:accept")
    public Result<Void> finish(@PathVariable Long id) {
        service.finish(id);
        return Result.ok();
    }

    @GetMapping("/groupon/page")
    @RequirePerm("trade:groupon:verify")
    public Result<Map<String, Object>> vouchers(@RequestParam(required = false) Integer status,
                                                @RequestParam(required = false) Long storeId,
                                                @RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "20") int pageSize) {
        return Result.ok(service.vouchers(status, storeId, pageNum, pageSize));
    }

    @PostMapping("/groupon/verify")
    @RequirePerm("trade:groupon:verify")
    public Result<Map<String, Object>> verify(@RequestBody Map<String, Object> body) {
        return Result.ok(service.verifyVoucher(body));
    }

    @PostMapping("/groupon/{id}/reverse")
    @RequirePerm("trade:groupon:verify")
    public Result<Void> reverse(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        service.reverseVoucher(id, body == null ? "" : SqlUtil.str(body.get("reason")));
        return Result.ok();
    }
}

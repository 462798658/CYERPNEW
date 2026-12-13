package com.chainpos.report;

import com.chainpos.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/report")
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard(@RequestParam(required = false) Long storeId) {
        return Result.ok(service.dashboard(storeId));
    }

    @GetMapping("/{code}")
    public Result<Map<String, Object>> report(@PathVariable String code,
                                              @RequestParam(required = false) String start,
                                              @RequestParam(required = false) String end,
                                              @RequestParam(required = false) Long storeId,
                                              @RequestParam(required = false) String keyword) {
        return Result.ok(service.report(code, start, end, storeId, keyword));
    }
}

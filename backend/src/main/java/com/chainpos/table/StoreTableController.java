package com.chainpos.table;

import com.chainpos.common.Result;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.RequirePerm;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/store-tables")
public class StoreTableController {
    private final StoreTableService service;

    public StoreTableController(StoreTableService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePerm("basic:table:list")
    public Result<Map<String, Object>> page(@RequestParam(required = false) Long storeId,
                                            @RequestParam(required = false) Long areaId,
                                            @RequestParam(required = false) Long tableTypeId,
                                            @RequestParam(required = false) Integer status,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String sortField,
                                            @RequestParam(required = false) String sortOrder,
                                            @RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(service.page(storeId, areaId, tableTypeId, status, keyword, sortField, sortOrder,
                pageNum, pageSize));
    }

    @GetMapping("/gen-code")
    @RequirePerm("basic:table:create")
    public Result<Map<String, Object>> genCode(@RequestParam(required = false) Long storeId) {
        return Result.ok(Map.of("tableCode", service.genCode(storeId)));
    }

    @GetMapping("/attach-fees")
    @RequirePerm("basic:table:list")
    public Result<List<Map<String, Object>>> attachFees(@RequestParam(required = false) Long storeId) {
        return Result.ok(service.attachFees(storeId));
    }

    @GetMapping("/{id}")
    @RequirePerm("basic:table:list")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(service.detail(id));
    }

    @PostMapping
    @RequirePerm("basic:table:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PutMapping("/{id}")
    @RequirePerm("basic:table:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/{id}/status")
    @RequirePerm("basic:table:status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        service.updateStatus(id, body.get("status") == null ? null : SqlUtil.intOf(body.get("status"), 1));
        return Result.ok();
    }

    @DeleteMapping("/batch")
    @RequirePerm("basic:table:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchDelete(ids(body.get("ids"))));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("basic:table:delete")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }

    @PostMapping("/batch-create")
    @RequirePerm("basic:table:batch")
    public Result<Map<String, Object>> batchCreate(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchCreate(body));
    }

    @PutMapping("/batch-update")
    @RequirePerm("basic:table:batch")
    public Result<Map<String, Object>> batchUpdate(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchUpdate(body));
    }

    @GetMapping("/{id}/qrcode")
    @RequirePerm("basic:table:qrcode")
    public ResponseEntity<byte[]> qrcode(@PathVariable Long id,
                                         @RequestParam(defaultValue = "0") int size,
                                         @RequestParam(defaultValue = "1") int inline) {
        byte[] data = service.qrcode(id, size <= 0 ? 300 : size);
        String disposition = inline == 1 ? "inline" : "attachment";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_PNG);
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                disposition + "; filename*=UTF-8''" + encode("qrcode-" + id + ".png"));
        headers.setCacheControl("no-store");
        return new ResponseEntity<>(data, headers, org.springframework.http.HttpStatus.OK);
    }

    @PostMapping("/qrcode/batch")
    @RequirePerm("basic:table:qrcode")
    public ResponseEntity<byte[]> qrcodeBatch(@RequestBody Map<String, Object> body) {
        Long storeId = SqlUtil.longOf(body.get("storeId"));
        byte[] data = service.qrcodeZip(storeId, ids(body.get("ids")));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/zip"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename*=UTF-8''" + encode("table-qrcodes.zip"));
        return new ResponseEntity<>(data, headers, org.springframework.http.HttpStatus.OK);
    }

    private List<Long> ids(Object value) {
        List<Long> out = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object o : list) {
                long id = SqlUtil.longOf(o);
                if (id > 0) out.add(id);
            }
        }
        return out;
    }

    private String encode(String name) {
        return URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
    }
}

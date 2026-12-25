package com.chainpos.dish;

import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dishes")
public class DishController {
    private final DishService service;

    public DishController(DishService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePerm("basic:dish:list")
    public Result<Map<String, Object>> list(@RequestParam Map<String, String> query) {
        return Result.ok(service.list(new java.util.LinkedHashMap<>(query)));
    }

    @GetMapping("/next-code")
    @RequirePerm("basic:dish:list")
    public Result<Map<String, Object>> nextCode() {
        return Result.ok(service.nextCode());
    }

    @GetMapping("/pinyin")
    @RequirePerm("basic:dish:list")
    public Result<Map<String, Object>> pinyin(@RequestParam(required = false) String name) {
        return Result.ok(service.pinyin(name == null ? "" : name));
    }

    @GetMapping("/{id}")
    @RequirePerm("basic:dish:list")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(service.detail(id));
    }

    @PostMapping
    @RequirePerm("basic:dish:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PutMapping("/{id}")
    @RequirePerm("basic:dish:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/{id}/status")
    @RequirePerm("basic:dish:status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer status = body.get("status") == null ? null : Integer.valueOf(String.valueOf(body.get("status")));
        return Result.ok(service.updateStatus(id, status));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("basic:dish:delete")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }

    @DeleteMapping("/batch")
    @RequirePerm("basic:dish:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchDelete(idsOf(body)));
    }

    @PutMapping("/batch-update")
    @RequirePerm("basic:dish:batch")
    public Result<Map<String, Object>> batchUpdate(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchUpdate(body));
    }

    @PostMapping("/batch-practice")
    @RequirePerm("basic:dish:batch")
    public Result<Map<String, Object>> batchPractice(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchPractice(body));
    }

    @PutMapping("/sort")
    @RequirePerm("basic:dish:sort")
    public Result<Map<String, Object>> sort(@RequestBody Map<String, Object> body) {
        return Result.ok(service.saveSort(body));
    }

    @PostMapping("/batch-price")
    @RequirePerm("basic:dish:price")
    public Result<Map<String, Object>> batchPrice(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchPrice(body));
    }

    @PostMapping("/image")
    @RequirePerm("basic:dish:image")
    public Result<Map<String, Object>> uploadImage(@RequestParam("file") MultipartFile file,
                                                   @RequestParam(required = false) String type) {
        return Result.ok(service.uploadImage(file, type));
    }

    @PostMapping("/import-images")
    @RequirePerm("basic:dish:image")
    public Result<Map<String, Object>> importImages(@RequestParam("file") MultipartFile file,
                                                    @RequestParam(required = false) String type) {
        return Result.ok(service.importImages(file, type));
    }

    @GetMapping("/import-template")
    @RequirePerm("basic:dish:import")
    public ResponseEntity<byte[]> template() {
        return download(service.template(), "菜品资料导入模板.xlsx");
    }

    @PostMapping("/import")
    @RequirePerm("basic:dish:import")
    public Result<Map<String, Object>> importFile(@RequestParam("file") MultipartFile file) {
        return Result.ok(service.importFile(file));
    }

    @GetMapping("/export")
    @RequirePerm("basic:dish:export")
    public ResponseEntity<byte[]> export(@RequestParam Map<String, String> query) {
        return download(service.export(new java.util.LinkedHashMap<>(query)), "菜品资料.xlsx");
    }

    private List<Object> idsOf(Map<String, Object> body) {
        List<Object> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) ids.addAll(list);
        return ids;
    }

    private ResponseEntity<byte[]> download(byte[] data, String filename) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename*=UTF-8''" + URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20"));
        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }
}

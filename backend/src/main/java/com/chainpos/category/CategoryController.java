package com.chainpos.category;

import com.chainpos.common.Result;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.RequirePerm;
import org.springframework.http.HttpHeaders;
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
import java.util.Map;

@RestController
@RequestMapping("/api/dish-categories")
public class CategoryController {
    private final DishCategoryService service;

    public CategoryController(DishCategoryService service) {
        this.service = service;
    }

    @GetMapping
    @RequirePerm("basic:category:list")
    public Result<Map<String, Object>> tree(@RequestParam(required = false) Integer status,
                                            @RequestParam(required = false) String keyword) {
        return Result.ok(service.tree(status, keyword));
    }

    @PostMapping
    @RequirePerm("basic:category:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PutMapping("/sort")
    @RequirePerm("basic:category:sort")
    public Result<Map<String, Object>> sort(@RequestBody Map<String, Object> body) {
        return Result.ok(service.saveSort(body));
    }

    @PutMapping("/{id}")
    @RequirePerm("basic:category:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/{id}/status")
    @RequirePerm("basic:category:status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.updateStatus(id, body.get("status") == null
                ? null : SqlUtil.intOf(body.get("status"), 1)));
    }

    @DeleteMapping("/{id}")
    @RequirePerm("basic:category:delete")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }

    @GetMapping("/import-template")
    @RequirePerm("basic:category:import")
    public ResponseEntity<byte[]> importTemplate() {
        byte[] data = service.importTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename*=UTF-8''" + encode("菜品分类导入模板.xlsx"));
        return new ResponseEntity<>(data, headers, org.springframework.http.HttpStatus.OK);
    }

    @PostMapping("/import")
    @RequirePerm("basic:category:import")
    public Result<Map<String, Object>> importFile(@RequestParam("file") MultipartFile file) {
        return Result.ok(service.importFile(file));
    }

    private String encode(String name) {
        return URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
    }
}

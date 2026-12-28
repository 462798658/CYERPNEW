package com.chainpos.practice;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PracticeController {
    private final PracticeService service;

    public PracticeController(PracticeService service) {
        this.service = service;
    }

    // ==================== 做法组 ====================

    @GetMapping("/practice-groups")
    @RequirePerm("basic:practice:list")
    public Result<Map<String, Object>> groups(@RequestParam Map<String, String> query) {
        return Result.ok(service.groups(new LinkedHashMap<>(query)));
    }

    @PostMapping("/practice-groups")
    @RequirePerm("basic:practice:create")
    public Result<Map<String, Object>> createGroup(@RequestBody Map<String, Object> body) {
        return Result.ok(service.createGroup(body));
    }

    @PutMapping("/practice-groups/sort")
    @RequirePerm("basic:practice:sort")
    public Result<Void> sortGroups(@RequestBody Map<String, Object> body) {
        service.sortGroups(idsOf(body));
        return Result.ok();
    }

    @PutMapping("/practice-groups/{id}")
    @RequirePerm("basic:practice:update")
    public Result<Map<String, Object>> updateGroup(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.updateGroup(id, body));
    }

    @DeleteMapping("/practice-groups/{id}")
    @RequirePerm("basic:practice:delete")
    public Result<Void> deleteGroup(@PathVariable Long id) {
        service.deleteGroup(id);
        return Result.ok();
    }

    // ==================== 做法 ====================

    @GetMapping("/practices")
    @RequirePerm("basic:practice:list")
    public Result<Map<String, Object>> list(@RequestParam Map<String, String> query) {
        return Result.ok(service.list(new LinkedHashMap<>(query)));
    }

    @PostMapping("/practices/batch")
    @RequirePerm("basic:practice:create")
    public Result<Map<String, Object>> batchCreate(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchCreate(body));
    }

    @PutMapping("/practices/global-sort")
    @RequirePerm("basic:practice:sort")
    public Result<Void> sortGlobal(@RequestBody Map<String, Object> body) {
        service.sortGlobal(idsOf(body));
        return Result.ok();
    }

    @PutMapping("/practices/group-sort")
    @RequirePerm("basic:practice:sort")
    public Result<Void> sortInGroup(@RequestBody Map<String, Object> body) {
        service.sortInGroup(Long.valueOf(String.valueOf(body.get("groupId"))), idsOf(body));
        return Result.ok();
    }

    @GetMapping("/practices/import-template")
    @RequirePerm("basic:practice:import")
    public ResponseEntity<byte[]> template() {
        return download(service.template(), "做法导入模板.xlsx");
    }

    @PostMapping("/practices/import")
    @RequirePerm("basic:practice:import")
    public Result<Map<String, Object>> importFile(@RequestParam("file") MultipartFile file,
                                                  @RequestParam(required = false) Boolean autoCreateGroup,
                                                  @RequestParam(required = false) Long storeId) {
        boolean autoCreate = autoCreateGroup == null || autoCreateGroup;
        return Result.ok(service.importFile(file, autoCreate, storeId));
    }

    @DeleteMapping("/practices/batch")
    @RequirePerm("basic:practice:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchDelete(idsOf(body)));
    }

    @PutMapping("/practices/{id}")
    @RequirePerm("basic:practice:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/practices/{id}/status")
    @RequirePerm("basic:practice:status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer status = body.get("status") == null ? null : Integer.valueOf(String.valueOf(body.get("status")));
        return Result.ok(service.updateStatus(id, status));
    }

    @DeleteMapping("/practices/{id}")
    @RequirePerm("basic:practice:delete")
    public Result<Void> delete(@PathVariable Long id,
                               @RequestParam(required = false, defaultValue = "false") boolean force) {
        service.delete(id, force);
        return Result.ok();
    }

    private List<Object> idsOf(Map<String, Object> body) {
        List<Object> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) ids.addAll(list);
        if (body.get("orderedIds") instanceof List<?> list) ids.addAll(list);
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

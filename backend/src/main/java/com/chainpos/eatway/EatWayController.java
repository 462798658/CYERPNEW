package com.chainpos.eatway;

import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class EatWayController {
    private final EatWayService service;

    public EatWayController(EatWayService service) {
        this.service = service;
    }

    // ==================== 吃法分组 ====================

    @GetMapping("/eat-way-groups")
    @RequirePerm("basic:eatway:list")
    public Result<List<Map<String, Object>>> groups(@RequestParam Map<String, String> query) {
        return Result.ok(service.groups(new LinkedHashMap<>(query)));
    }

    @PostMapping("/eat-way-groups")
    @RequirePerm("basic:eatway:create")
    public Result<Map<String, Object>> createGroup(@RequestBody Map<String, Object> body) {
        return Result.ok(service.createGroup(body));
    }

    @PutMapping("/eat-way-groups/sort")
    @RequirePerm("basic:eatway:sort")
    public Result<Void> sortGroups(@RequestBody Map<String, Object> body) {
        service.sortGroups(idsOf(body));
        return Result.ok();
    }

    @PutMapping("/eat-way-groups/{id}")
    @RequirePerm("basic:eatway:update")
    public Result<Map<String, Object>> updateGroup(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.updateGroup(id, body));
    }

    @DeleteMapping("/eat-way-groups/{id}")
    @RequirePerm("basic:eatway:delete")
    public Result<Void> deleteGroup(@PathVariable Long id) {
        service.deleteGroup(id);
        return Result.ok();
    }

    // ==================== 吃法 ====================

    @GetMapping("/eat-ways")
    @RequirePerm("basic:eatway:list")
    public Result<Map<String, Object>> list(@RequestParam Map<String, String> query) {
        return Result.ok(service.list(new LinkedHashMap<>(query)));
    }

    /** 业务下拉（菜品资料 / 点餐端），仅返回启用吃法与启用分组 */
    @GetMapping("/eat-ways/options")
    public Result<List<Map<String, Object>>> options(@RequestParam Map<String, String> query) {
        return Result.ok(service.options(new LinkedHashMap<>(query)));
    }

    @PostMapping("/eat-ways")
    @RequirePerm("basic:eatway:create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(service.create(body));
    }

    @PutMapping("/eat-ways/global-sort")
    @RequirePerm("basic:eatway:sort")
    public Result<Void> sortGlobal(@RequestBody Map<String, Object> body) {
        service.sortGlobal(idsOf(body));
        return Result.ok();
    }

    @PutMapping("/eat-ways/group-sort")
    @RequirePerm("basic:eatway:sort")
    public Result<Void> sortInGroup(@RequestBody Map<String, Object> body) {
        service.sortInGroup(com.chainpos.common.SqlUtil.longOf(body.get("groupId")), idsOf(body));
        return Result.ok();
    }

    @PutMapping("/eat-ways/{id}")
    @RequirePerm("basic:eatway:update")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(service.update(id, body));
    }

    @PatchMapping("/eat-ways/{id}/status")
    @RequirePerm("basic:eatway:status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer status = body.get("status") == null ? null : Integer.valueOf(String.valueOf(body.get("status")));
        return Result.ok(service.updateStatus(id, status));
    }

    @DeleteMapping("/eat-ways/batch")
    @RequirePerm("basic:eatway:delete")
    public Result<Map<String, Object>> batchDelete(@RequestBody Map<String, Object> body) {
        return Result.ok(service.batchDelete(idsOf(body)));
    }

    @DeleteMapping("/eat-ways/{id}")
    @RequirePerm("basic:eatway:delete")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }

    // ==================== 出品档口 ====================

    @GetMapping("/output-stations/options")
    public Result<List<Map<String, Object>>> stationOptions(@RequestParam Map<String, String> query) {
        return Result.ok(service.stationOptions(new LinkedHashMap<>(query)));
    }

    private static List<Object> idsOf(Map<String, Object> body) {
        List<Object> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) ids.addAll(list);
        return ids;
    }
}

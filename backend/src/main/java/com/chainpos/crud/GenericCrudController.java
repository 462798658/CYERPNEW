package com.chainpos.crud;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.PageResult;
import com.chainpos.common.Result;
import com.chainpos.security.PermissionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 元数据驱动的通用 CRUD。仅开放 CrudRegistry 白名单资源；
 * 租户与门店范围由拦截器 + 本控制器双重约束。
 */
@RestController
@RequestMapping("/api/crud/{resource}")
public class GenericCrudController {
    private static final Set<String> RESERVED = Set.of(
            "pageNum", "pageSize", "keyword", "dateStart", "dateEnd", "sortBy", "sortOrder");

    private final CrudRegistry registry;
    private final PermissionService perms;
    private final ObjectMapper json;
    private final com.chainpos.common.IdGen idGen;

    public GenericCrudController(CrudRegistry registry, PermissionService perms, ObjectMapper json,
                                 com.chainpos.common.IdGen idGen) {
        this.registry = registry;
        this.perms = perms;
        this.json = json;
        this.idGen = idGen;
    }

    @GetMapping("/meta")
    public Result<Map<String, Object>> meta(@PathVariable String resource) {
        CrudRegistry.ResourceMeta m = registry.require(resource);
        perms.require(m.perm);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("resource", m.resource);
        out.put("label", m.label);
        out.put("perm", m.perm);
        out.put("readOnly", m.readOnly);
        out.put("storeScoped", m.storeScoped);
        out.put("columns", m.columns);
        out.put("refs", m.refs);
        return Result.ok(out);
    }

    @GetMapping("/page")
    public Result<PageResult<Map<String, Object>>> page(@PathVariable String resource, HttpServletRequest request) {
        CrudRegistry.ResourceMeta m = registry.require(resource);
        perms.require(m.perm);
        int pageNum = intParam(request, "pageNum", 1);
        int pageSize = Math.min(intParam(request, "pageSize", 20), 200);
        QueryWrapper<Object> qw = new QueryWrapper<>();
        if (m.softDelete) {
            qw.eq("deleted_flag", 0);
        }
        applyStoreScope(qw, m);
        String keyword = request.getParameter("keyword");
        if (keyword != null && !keyword.isBlank()) {
            List<CrudRegistry.ColumnMeta> searchable = m.columns.stream()
                    .filter(c -> c.type.startsWith("VARCHAR") || c.type.startsWith("TEXT"))
                    .filter(c -> c.field.endsWith("Name") || c.field.endsWith("No") || c.field.endsWith("Code")
                            || c.field.endsWith("Phone") || c.field.equals("remark"))
                    .limit(6).toList();
            if (!searchable.isEmpty()) {
                qw.and(w -> {
                    for (CrudRegistry.ColumnMeta c : searchable) {
                        w.or().like(c.column, keyword);
                    }
                });
            }
        }
        Map<String, CrudRegistry.ColumnMeta> byField = new HashMap<>();
        m.columns.forEach(c -> byField.put(c.field, c));
        for (Map.Entry<String, String[]> e : request.getParameterMap().entrySet()) {
            String key = e.getKey();
            if (RESERVED.contains(key) || e.getValue().length == 0 || e.getValue()[0].isBlank()) {
                continue;
            }
            CrudRegistry.ColumnMeta col = byField.get(key);
            if (col == null) {
                continue;
            }
            qw.eq(col.column, convert(col, e.getValue()[0]));
        }
        String dateStart = request.getParameter("dateStart");
        String dateEnd = request.getParameter("dateEnd");
        boolean hasBizDate = m.columns.stream().anyMatch(c -> c.field.equals("businessDate"));
        if (hasBizDate && dateStart != null && !dateStart.isBlank()) {
            qw.ge("business_date", dateStart);
        }
        if (hasBizDate && dateEnd != null && !dateEnd.isBlank()) {
            qw.le("business_date", dateEnd);
        }
        qw.orderByDesc("id");
        IPage<Object> page = m.mapper.selectPage(new Page<>(pageNum, pageSize), qw);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object row : page.getRecords()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = json.convertValue(row, Map.class);
            rows.add(map);
        }
        return Result.ok(PageResult.of(page.getTotal(), rows));
    }

    @GetMapping("/options")
    public Result<List<Map<String, Object>>> options(@PathVariable String resource,
                                                     @RequestParam(required = false) String keyword) {
        CrudRegistry.ResourceMeta m = registry.require(resource);
        perms.require(m.perm);
        String labelField = CrudRegistry.LABEL_FIELDS.getOrDefault(resource, "id");
        String labelColumn = labelField.replaceAll("([A-Z])", "_$1").toLowerCase();
        QueryWrapper<Object> qw = new QueryWrapper<>();
        if (m.softDelete) {
            qw.eq("deleted_flag", 0);
        }
        if (m.storeScoped) {
            applyStoreScope(qw, m);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.like(labelColumn, keyword);
        }
        qw.last("LIMIT 500");
        List<Object> list = m.mapper.selectList(qw);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object row : list) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("value", read(row, "id"));
            item.put("label", read(row, labelField));
            out.add(item);
        }
        return Result.ok(out);
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable String resource, @PathVariable Long id) {
        CrudRegistry.ResourceMeta m = registry.require(resource);
        perms.require(m.perm);
        Object row = m.mapper.selectById(id);
        if (row == null) {
            throw new BizException(404, "记录不存在");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> map = json.convertValue(row, Map.class);
        return Result.ok(map);
    }

    @PostMapping
    public Result<Map<String, Object>> create(@PathVariable String resource, @RequestBody Map<String, Object> body) {
        CrudRegistry.ResourceMeta m = registry.require(resource);
        perms.require(m.perm);
        if (m.readOnly) {
            throw new BizException(403, "该资源只读");
        }
        Object entity = json.convertValue(body, m.entityClass);
        if (read(entity, "id") == null) {
            set(entity, "id", idGen.next());
        }
        set(entity, "tenantId", Ctx.tenantId());
        if (m.storeScoped) {
            Long storeId = toLong(read(entity, "storeId"));
            if (Ctx.isStoreScoped() || storeId == null || storeId == 0) {
                storeId = Ctx.currentStoreId();
            } else if (!Ctx.hasStore(storeId)) {
                throw new BizException(403, "无权操作该门店数据");
            }
            set(entity, "storeId", storeId);
        }
        set(entity, "createdBy", Ctx.userId());
        set(entity, "createdAt", LocalDateTime.now());
        set(entity, "updatedAt", LocalDateTime.now());
        m.mapper.insert(entity);
        @SuppressWarnings("unchecked")
        Map<String, Object> map = json.convertValue(entity, Map.class);
        return Result.ok(map);
    }

    @PutMapping("/{id}")
    public Result<Map<String, Object>> update(@PathVariable String resource, @PathVariable Long id,
                                              @RequestBody Map<String, Object> body) {
        CrudRegistry.ResourceMeta m = registry.require(resource);
        perms.require(m.perm);
        if (m.readOnly) {
            throw new BizException(403, "该资源只读");
        }
        Object existing = m.mapper.selectById(id);
        if (existing == null) {
            throw new BizException(404, "记录不存在");
        }
        if (m.storeScoped && Ctx.isStoreScoped()) {
            Long storeId = toLong(read(existing, "storeId"));
            if (!Objects.equals(storeId, Ctx.currentStoreId())) {
                throw new BizException(403, "无权操作该门店数据");
            }
        }
        body.remove("id");
        body.remove("tenantId");
        if (m.storeScoped && Ctx.isStoreScoped()) {
            body.remove("storeId");
        }
        try {
            json.updateValue(existing, body);
        } catch (Exception e) {
            throw new BizException("参数格式错误：" + e.getMessage());
        }
        set(existing, "updatedAt", LocalDateTime.now());
        set(existing, "updatedBy", Ctx.userId());
        m.mapper.updateById(existing);
        @SuppressWarnings("unchecked")
        Map<String, Object> map = json.convertValue(existing, Map.class);
        return Result.ok(map);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable String resource, @PathVariable Long id) {
        CrudRegistry.ResourceMeta m = registry.require(resource);
        perms.require(m.perm);
        if (m.readOnly) {
            throw new BizException(403, "该资源只读");
        }
        Object existing = m.mapper.selectById(id);
        if (existing == null) {
            throw new BizException(404, "记录不存在");
        }
        if (m.storeScoped && Ctx.isStoreScoped()) {
            Long storeId = toLong(read(existing, "storeId"));
            if (!Objects.equals(storeId, Ctx.currentStoreId())) {
                throw new BizException(403, "无权操作该门店数据");
            }
        }
        if (m.softDelete) {
            set(existing, "deletedFlag", 1);
            set(existing, "deletedAt", LocalDateTime.now());
            set(existing, "updatedAt", LocalDateTime.now());
            m.mapper.updateById(existing);
        } else {
            m.mapper.deleteById(id);
        }
        return Result.ok();
    }

    private void applyStoreScope(QueryWrapper<Object> qw, CrudRegistry.ResourceMeta m) {
        if (!m.storeScoped) {
            return;
        }
        if (Ctx.isStoreScoped()) {
            Long sid = Ctx.currentStoreId();
            if (sid != null && sid > 0) {
                qw.eq("store_id", sid);
            } else if (Ctx.user() != null && Ctx.user().getStoreIds() != null) {
                qw.in("store_id", Ctx.user().getStoreIds());
            }
        } else {
            Long sid = Ctx.currentStoreId();
            if (sid != null && sid > 0) {
                qw.eq("store_id", sid);
            }
        }
    }

    private Object convert(CrudRegistry.ColumnMeta col, String value) {
        try {
            if (col.type.startsWith("BIGINT") || col.type.startsWith("INT") || col.type.startsWith("TINYINT")) {
                return Long.parseLong(value);
            }
            if (col.type.startsWith("DECIMAL")) {
                return new BigDecimal(value);
            }
        } catch (NumberFormatException ignored) {
        }
        return value;
    }

    private int intParam(HttpServletRequest request, String name, int def) {
        try {
            return Integer.parseInt(request.getParameter(name));
        } catch (Exception e) {
            return def;
        }
    }

    private Long toLong(Object v) {
        if (v == null) {
            return 0L;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    static Object read(Object bean, String field) {
        try {
            Field f = find(bean.getClass(), field);
            if (f == null) {
                return null;
            }
            f.setAccessible(true);
            return f.get(bean);
        } catch (Exception e) {
            return null;
        }
    }

    static void set(Object bean, String field, Object value) {
        try {
            Field f = find(bean.getClass(), field);
            if (f == null) {
                return;
            }
            f.setAccessible(true);
            if (value == null) {
                f.set(bean, null);
            } else if (f.getType() == Long.class || f.getType() == long.class) {
                f.set(bean, toLongStatic(value));
            } else if (f.getType() == Integer.class || f.getType() == int.class) {
                f.set(bean, Integer.parseInt(String.valueOf(value)));
            } else {
                f.set(bean, value);
            }
        } catch (Exception ignored) {
        }
    }

    private static Long toLongStatic(Object v) {
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static Field find(Class<?> cls, String name) {
        Class<?> c = cls;
        while (c != null && c != Object.class) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            }
        }
        return null;
    }
}

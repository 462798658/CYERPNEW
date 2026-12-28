package com.chainpos.unit;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 单位设置：计量单位字典。
 * 门店归属：store_id=0 为总部下发（门店只读、全店可选），store_id>0 为门店自建、仅本店可见。
 * 删除：被菜品或原料引用时禁止删除，引导改为停用；批量删除整体拦截。
 */
@Service
public class UnitService {
    private static final int MAX_NAME_LENGTH = 10;

    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public UnitService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    // ==================== 列表 ====================

    public Map<String, Object> list(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        int status = SqlUtil.intOf(q.get("status"), 1);
        String keyword = SqlUtil.str(q.get("keyword"));
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        StringBuilder where = new StringBuilder(" WHERE tenant_id = ? AND deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            where.append(" AND store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            where.append(" AND store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (status >= 0) {
            where.append(" AND status = ?");
            args.add(status);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND unit_name LIKE ?");
            args.add("%" + keyword + "%");
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM prod_unit" + where, Long.class, args.toArray());
        String orderBy = orderBy(SqlUtil.str(q.get("sortField")), SqlUtil.str(q.get("sortOrder")).toLowerCase());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM prod_unit" + where + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?", pageArgs.toArray());

        List<Long> ids = new ArrayList<>();
        for (Map<String, Object> r : rows) ids.add(SqlUtil.longOf(r.get("id")));
        Map<Long, Map<String, Integer>> refs = refCounts(ids);

        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            long id = SqlUtil.longOf(r.get("id"));
            long storeId = SqlUtil.longOf(r.get("store_id"));
            Map<String, Integer> ref = refs.getOrDefault(id, Map.of());
            int dishRefs = ref.getOrDefault("dish", 0);
            int materialRefs = ref.getOrDefault("material", 0);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(id));
            m.put("storeId", storeId);
            m.put("storeName", storeId <= 0 ? "全部门店" : storeName(storeId));
            m.put("unitName", r.get("unit_name"));
            m.put("unitCode", SqlUtil.str(r.get("unit_code")));
            m.put("sortNo", SqlUtil.intOf(r.get("sort_no"), 0));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            m.put("dishRefCount", dishRefs);
            m.put("materialRefCount", materialRefs);
            m.put("refCount", dishRefs + materialRefs);
            m.put("readOnly", readOnly(storeId));
            m.put("updatedAt", r.get("updated_at"));
            records.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        out.put("scopeStoreId", scopeStore);
        return out;
    }

    private String orderBy(String field, String order) {
        String column = switch (field) {
            case "unitName" -> "unit_name";
            case "sortNo" -> "sort_no";
            case "status" -> "status";
            default -> "";
        };
        if (!column.isEmpty() && ("asc".equals(order) || "desc".equals(order))) {
            String direction = "desc".equals(order) ? "DESC" : "ASC";
            return column + " " + direction + ", id";
        }
        return "sort_no, id";
    }

    /** 业务下拉：仅启用，按排序号升序 */
    public List<Map<String, Object>> options(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        String keyword = SqlUtil.str(q.get("keyword"));
        StringBuilder sql = new StringBuilder("""
                SELECT id, unit_name FROM prod_unit
                WHERE tenant_id = ? AND deleted_flag = 0 AND status = 1
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            sql.append(" AND store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            sql.append(" AND store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (!keyword.isEmpty()) {
            sql.append(" AND unit_name LIKE ?");
            args.add("%" + keyword + "%");
        }
        sql.append(" ORDER BY sort_no, id");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            String name = SqlUtil.str(r.get("unit_name"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("label", name);
            m.put("value", name);
            out.add(m);
        }
        return out;
    }

    /** 新增抽屉建议排序号：可见范围最大排序号 + 1 */
    public Map<String, Object> nextSort(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        StringBuilder sql = new StringBuilder(
                "SELECT COALESCE(MAX(sort_no), 0) FROM prod_unit WHERE tenant_id = ? AND deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            sql.append(" AND store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            sql.append(" AND store_id IN (0, ?)");
            args.add(storeFilter);
        }
        Integer max = jdbc.queryForObject(sql.toString(), Integer.class, args.toArray());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sortNo", (max == null ? 0 : max) + 1);
        return out;
    }

    // ==================== 新增 / 修改 ====================

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        long storeId = targetStore(body);
        String name = checkName(body.get("unitName"));
        assertNameUnique(name, storeId, null);
        int sortNo = checkSortNo(body.get("sortNo"));
        if (sortNo < 0) sortNo = nextSortNo(storeId);
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO prod_unit (id, tenant_id, store_id, unit_code, unit_name, sort_no, status,
                    created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?,?)
                """, id, Ctx.tenantId(), storeId, "U" + id, name, sortNo, 1, Ctx.userId(), Ctx.userId());
        return rowOf(id);
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        String name = checkName(body.get("unitName"));
        assertNameUnique(name, SqlUtil.longOf(row.get("store_id")), id);
        int sortNo = checkSortNo(body.get("sortNo"));
        if (sortNo < 0) sortNo = SqlUtil.intOf(row.get("sort_no"), 0);
        jdbc.update("""
                UPDATE prod_unit SET unit_name = ?, sort_no = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """, name, sortNo, Ctx.userId(), id, Ctx.tenantId());
        if (!name.equals(SqlUtil.str(row.get("unit_name")))) {
            jdbc.update("UPDATE prod_dish SET unit_name = ? WHERE tenant_id = ? AND unit_id = ?",
                    name, Ctx.tenantId(), id);
        }
        return rowOf(id);
    }

    @Transactional
    public Map<String, Object> updateStatus(long id, Integer status) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确，仅支持启用/停用");
        jdbc.update("UPDATE prod_unit SET status = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", status, Ctx.userId(), id, Ctx.tenantId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", String.valueOf(id));
        out.put("status", status);
        return out;
    }

    @Transactional
    public void delete(long id) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        String reason = refDetail(id);
        if (reason != null) throw new BizException("该单位" + reason + "，无法删除，建议停用");
        jdbc.update("UPDATE prod_unit SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
    }

    /** 批量删除：任一条被引用则整体拦截，不做部分删除 */
    @Transactional
    public Map<String, Object> batchDelete(List<Object> ids) {
        List<String> blocked = new ArrayList<>();
        List<Long> deletable = new ArrayList<>();
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            Map<String, Object> row = load(id);
            assertWritable(SqlUtil.longOf(row.get("store_id")));
            String reason = refDetail(id);
            if (reason != null) {
                blocked.add(SqlUtil.str(row.get("unit_name")) + "（" + reason + "）");
            } else {
                deletable.add(id);
            }
        }
        if (!blocked.isEmpty()) {
            throw new BizException("以下单位" + String.join("、", blocked) + "，无法删除，请改为停用");
        }
        for (Long id : deletable) {
            jdbc.update("UPDATE prod_unit SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", deletable.size());
        out.put("failCount", 0);
        out.put("failures", new ArrayList<>());
        return out;
    }

    private String refDetail(long id) {
        Map<String, Integer> ref = refCounts(List.of(id)).getOrDefault(id, Map.of());
        int dishRefs = ref.getOrDefault("dish", 0);
        int materialRefs = ref.getOrDefault("material", 0);
        if (dishRefs + materialRefs <= 0) return null;
        List<String> parts = new ArrayList<>();
        if (dishRefs > 0) parts.add(dishRefs + " 个菜品");
        if (materialRefs > 0) parts.add(materialRefs + " 个原料");
        return "已被 " + String.join("、", parts) + "引用";
    }

    private Map<Long, Map<String, Integer>> refCounts(List<Long> ids) {
        Map<Long, Map<String, Integer>> out = new LinkedHashMap<>();
        if (ids.isEmpty()) return out;
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.addAll(ids);
        String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT unit_id, COUNT(*) AS c FROM prod_dish WHERE tenant_id = ? AND deleted_flag = 0 "
                        + "AND unit_id IN (" + placeholders + ") GROUP BY unit_id", args.toArray())) {
            out.computeIfAbsent(SqlUtil.longOf(r.get("unit_id")), k -> new LinkedHashMap<>())
                    .put("dish", SqlUtil.intOf(r.get("c"), 0));
        }
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT unit_id, COUNT(*) AS c FROM inv_material WHERE tenant_id = ? AND deleted_flag = 0 "
                        + "AND unit_id IN (" + placeholders + ") GROUP BY unit_id", args.toArray())) {
            out.computeIfAbsent(SqlUtil.longOf(r.get("unit_id")), k -> new LinkedHashMap<>())
                    .put("material", SqlUtil.intOf(r.get("c"), 0));
        }
        return out;
    }

    private Map<String, Object> rowOf(long id) {
        Map<String, Object> row = load(id);
        long storeId = SqlUtil.longOf(row.get("store_id"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("storeId", storeId);
        m.put("storeName", storeId <= 0 ? "全部门店" : storeName(storeId));
        m.put("unitName", row.get("unit_name"));
        m.put("unitCode", SqlUtil.str(row.get("unit_code")));
        m.put("sortNo", SqlUtil.intOf(row.get("sort_no"), 0));
        m.put("status", SqlUtil.intOf(row.get("status"), 1));
        m.put("readOnly", readOnly(storeId));
        return m;
    }

    // ==================== 校验与工具 ====================

    private long targetStore(Map<String, Object> body) {
        if (storeScoped()) return requireStore();
        long storeId = SqlUtil.longOf(body.get("storeId"));
        if (storeId > 0) {
            Long count = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM sys_store WHERE tenant_id = ? AND id = ? AND deleted_flag = 0
                    """, Long.class, Ctx.tenantId(), storeId);
            if (count == null || count == 0) throw new BizException("门店不存在");
        }
        return storeId;
    }

    private String checkName(Object raw) {
        String name = SqlUtil.str(raw);
        if (name.isEmpty()) throw new BizException("请填写单位名称");
        if (name.length() > MAX_NAME_LENGTH) throw new BizException("单位名称不能超过 " + MAX_NAME_LENGTH + " 个字");
        return name;
    }

    private int checkSortNo(Object raw) {
        if (raw == null || SqlUtil.str(raw).isEmpty()) return -1;
        int sortNo;
        try {
            sortNo = Integer.parseInt(SqlUtil.str(raw));
        } catch (NumberFormatException e) {
            throw new BizException("排序号必须为整数");
        }
        if (sortNo < 0) throw new BizException("排序号不能为负数");
        return sortNo;
    }

    private void assertNameUnique(String name, long storeId, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM prod_unit WHERE tenant_id = ? AND store_id = ? AND unit_name = ? "
                + "AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name, excludeId);
        if (count != null && count > 0) throw new BizException("单位名称已存在");
    }

    private int nextSortNo(long storeId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(sort_no), 0) FROM prod_unit
                WHERE tenant_id = ? AND deleted_flag = 0 AND store_id IN (0, ?)
                """, Integer.class, Ctx.tenantId(), storeId);
        return (max == null ? 0 : max) + 1;
    }

    private String storeName(long storeId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT store_name FROM sys_store WHERE id = ? AND tenant_id = ?", storeId, Ctx.tenantId());
        return rows.isEmpty() ? "门店" : SqlUtil.str(rows.get(0).get("store_name"));
    }

    private Map<String, Object> load(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM prod_unit WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("单位不存在或已删除");
        return rows.get(0);
    }

    private void assertWritable(long storeId) {
        if (storeScoped() && storeId != requireStore()) {
            throw new BizException("总部下发的单位门店仅可查看");
        }
    }

    private boolean readOnly(long storeId) {
        return storeScoped() && storeId != requireStore();
    }

    private boolean storeScoped() {
        return Ctx.user() != null && Ctx.user().isStoreScoped();
    }

    private long requireStore() {
        long sid = Ctx.currentStoreId();
        if (sid <= 0) throw new BizException("请先选择门店");
        return sid;
    }
}

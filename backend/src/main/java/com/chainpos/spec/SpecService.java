package com.chainpos.spec;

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
 * 规格设置：菜品规格字典（仅维护名称、排序号与状态）。
 * 门店归属：store_id=0 为总部下发（门店只读、全店可选），store_id>0 为门店自建、仅本店可见。
 * 规格价格、库存、条码、单位等属于菜品资料的多规格配置，不在本模块维护。
 */
@Service
public class SpecService {
    private static final int MAX_NAME_LENGTH = 20;

    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public SpecService(JdbcTemplate jdbc, IdGen idGen) {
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
            where.append(" AND spec_name LIKE ?");
            args.add("%" + keyword + "%");
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM prod_spec_dict" + where, Long.class, args.toArray());
        String orderBy = orderBy(SqlUtil.str(q.get("sortField")), SqlUtil.str(q.get("sortOrder")).toLowerCase());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM prod_spec_dict" + where + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?",
                pageArgs.toArray());

        Map<Long, Integer> refs = refCounts(rows);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            long id = SqlUtil.longOf(r.get("id"));
            long storeId = SqlUtil.longOf(r.get("store_id"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(id));
            m.put("storeId", storeId);
            m.put("storeName", storeId <= 0 ? "全部门店" : storeName(storeId));
            m.put("specName", r.get("spec_name"));
            m.put("sortNo", SqlUtil.intOf(r.get("sort"), 0));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            m.put("refCount", refs.getOrDefault(id, 0));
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
            case "specName" -> "spec_name";
            case "sortNo" -> "sort";
            case "status" -> "status";
            default -> "";
        };
        if (!column.isEmpty() && ("asc".equals(order) || "desc".equals(order))) {
            String direction = "desc".equals(order) ? "DESC" : "ASC";
            return column + " " + direction + ", id";
        }
        return "sort, id";
    }

    /** 业务下拉：仅启用，按排序号升序 */
    public List<Map<String, Object>> options(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        String keyword = SqlUtil.str(q.get("keyword"));
        StringBuilder sql = new StringBuilder("""
                SELECT id, spec_name FROM prod_spec_dict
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
            sql.append(" AND spec_name LIKE ?");
            args.add("%" + keyword + "%");
        }
        sql.append(" ORDER BY sort, id");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            String name = SqlUtil.str(r.get("spec_name"));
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
                "SELECT COALESCE(MAX(sort), 0) FROM prod_spec_dict WHERE tenant_id = ? AND deleted_flag = 0");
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
        String name = checkName(body.get("specName"));
        assertNameUnique(name, storeId, null);
        int sortNo = checkSortNo(body.get("sortNo"));
        if (sortNo < 0) sortNo = nextSortNo(storeId);
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO prod_spec_dict (id, tenant_id, store_id, spec_name, sort, status, created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?)
                """, id, Ctx.tenantId(), storeId, name, sortNo, 1, Ctx.userId(), Ctx.userId());
        return rowOf(id);
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        String name = checkName(body.get("specName"));
        assertNameUnique(name, SqlUtil.longOf(row.get("store_id")), id);
        int sortNo = checkSortNo(body.get("sortNo"));
        if (sortNo < 0) sortNo = SqlUtil.intOf(row.get("sort"), 0);
        jdbc.update("""
                UPDATE prod_spec_dict SET spec_name = ?, sort = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """, name, sortNo, Ctx.userId(), id, Ctx.tenantId());
        String oldName = SqlUtil.str(row.get("spec_name"));
        if (!name.equals(oldName)) {
            jdbc.update("UPDATE prod_dish_spec SET spec_name = ? WHERE tenant_id = ? AND (spec_id = ? "
                    + "OR (spec_id = 0 AND spec_name = ?))", name, Ctx.tenantId(), id, oldName);
        }
        return rowOf(id);
    }

    @Transactional
    public Map<String, Object> updateStatus(long id, Integer status) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确，仅支持启用/停用");
        jdbc.update("UPDATE prod_spec_dict SET status = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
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
        int refs = refCount(id, SqlUtil.str(row.get("spec_name")));
        if (refs > 0) throw new BizException("该规格已被 " + refs + " 个菜品引用，无法删除，建议停用");
        jdbc.update("UPDATE prod_spec_dict SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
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
            int refs = refCount(id, SqlUtil.str(row.get("spec_name")));
            if (refs > 0) {
                blocked.add(SqlUtil.str(row.get("spec_name")) + "（已被 " + refs + " 个菜品引用）");
            } else {
                deletable.add(id);
            }
        }
        if (!blocked.isEmpty()) {
            throw new BizException("以下规格无法删除，请改为停用：" + String.join("、", blocked));
        }
        for (Long id : deletable) {
            jdbc.update("UPDATE prod_spec_dict SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", deletable.size());
        out.put("failCount", 0);
        out.put("failures", new ArrayList<>());
        return out;
    }

    private Map<Long, Integer> refCounts(List<Map<String, Object>> rows) {
        Map<Long, Integer> out = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            long id = SqlUtil.longOf(r.get("id"));
            out.put(id, refCount(id, SqlUtil.str(r.get("spec_name"))));
        }
        return out;
    }

    private int refCount(long id, String name) {
        if (name.isEmpty()) return 0;
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(DISTINCT s.dish_id) FROM prod_dish_spec s
                JOIN prod_dish d ON d.id = s.dish_id AND d.tenant_id = s.tenant_id AND d.deleted_flag = 0
                WHERE s.tenant_id = ? AND (s.spec_id = ? OR s.spec_name = ?)
                """, Integer.class, Ctx.tenantId(), id, name);
        return count == null ? 0 : count;
    }

    private Map<String, Object> rowOf(long id) {
        Map<String, Object> row = load(id);
        long storeId = SqlUtil.longOf(row.get("store_id"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("storeId", storeId);
        m.put("storeName", storeId <= 0 ? "全部门店" : storeName(storeId));
        m.put("specName", row.get("spec_name"));
        m.put("sortNo", SqlUtil.intOf(row.get("sort"), 0));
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
        if (name.isEmpty()) throw new BizException("请填写规格名称");
        if (name.length() > MAX_NAME_LENGTH) throw new BizException("规格名称不能超过 " + MAX_NAME_LENGTH + " 个字");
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
        String sql = "SELECT COUNT(*) FROM prod_spec_dict WHERE tenant_id = ? AND store_id = ? AND spec_name = ? "
                + "AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name, excludeId);
        if (count != null && count > 0) throw new BizException("规格名称已存在");
    }

    private int nextSortNo(long storeId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(sort), 0) FROM prod_spec_dict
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
                SELECT * FROM prod_spec_dict WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("规格不存在或已删除");
        return rows.get(0);
    }

    private void assertWritable(long storeId) {
        if (storeScoped() && storeId != requireStore()) {
            throw new BizException("总部下发的规格门店仅可查看");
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

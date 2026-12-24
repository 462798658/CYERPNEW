package com.chainpos.area;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class StoreAreaService {
    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public StoreAreaService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    private long resolveStore(Long requested) {
        long storeId = requested != null && requested > 0 ? requested : Ctx.currentStoreId();
        if (storeId <= 0) throw new BizException("请先选择门店");
        if (!Ctx.hasStore(storeId)) throw new BizException(403, "无权操作该门店");
        storeStatus(storeId);
        return storeId;
    }

    private int storeStatus(long storeId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT tenant_id, status FROM sys_store WHERE id = ? AND deleted_flag = 0", storeId);
        if (rows.isEmpty()) throw new BizException("门店不存在");
        long tenantId = SqlUtil.longOf(rows.get(0).get("tenant_id"));
        if (!Ctx.isPlatform() && tenantId != Ctx.tenantId()) throw new BizException(403, "无权操作该门店");
        return SqlUtil.intOf(rows.get(0).get("status"), 1);
    }

    private void assertWritable(long storeId) {
        if (storeStatus(storeId) != 1) throw new BizException("门店已停用，仅可查看");
    }

    public Map<String, Object> page(Long storeId, Integer status, String keyword, String sortField, String sortOrder,
                                    int pageNum, int pageSize) {
        long sid = resolveStore(storeId);
        int size = Math.min(100, Math.max(5, pageSize));
        int num = Math.max(1, pageNum);
        StringBuilder where = new StringBuilder(" WHERE tenant_id = ? AND store_id = ? AND deleted_flag = 0");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), sid));
        if (status != null && status >= 0) {
            where.append(" AND status = ?");
            args.add(status);
        }
        String kw = keyword == null ? "" : keyword.trim();
        if (!kw.isEmpty()) {
            where.append(" AND area_name LIKE ?");
            args.add("%" + kw + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM biz_area" + where, Long.class, args.toArray());
        args.add(size);
        args.add((num - 1) * size);
        String orderColumn = switch (sortField == null ? "" : sortField) {
            case "areaName" -> "area_name";
            case "status" -> "status";
            case "sortNo" -> "sort";
            default -> "sort";
        };
        String direction = "desc".equalsIgnoreCase(sortOrder) ? "DESC" : "ASC";
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM biz_area" + where + " ORDER BY " + orderColumn + " " + direction
                        + ", created_at ASC, id ASC LIMIT ? OFFSET ?", args.toArray());
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> row : rows) records.add(view(row));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("records", records);
        out.put("pageNum", num);
        out.put("pageSize", size);
        out.put("storeStatus", storeStatus(sid));
        return out;
    }

    public Map<String, Object> detail(long id) {
        return view(load(id));
    }

    public Map<String, Object> create(Map<String, Object> body) {
        long storeId = resolveStore(SqlUtil.longOf(body.get("storeId")));
        assertWritable(storeId);
        String name = checkName(body.get("areaName"), null, storeId);
        Integer sortNo = sortNo(body.get("sortNo"), storeId);
        List<Long> categoryIds = checkCategories(body.get("categoryIds"));
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO biz_area (id, tenant_id, store_id, area_code, area_name, area_type, min_charge,
                    service_charge_rate, category_ids, sort, status, created_at, updated_at, deleted_flag)
                VALUES (?,?,?,?,?,1,0,0,?,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0)
                """, id, Ctx.tenantId(), storeId, "A" + storeId + System.currentTimeMillis(), name,
                toJson(categoryIds), sortNo);
        return detail(id);
    }

    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> area = load(id);
        long storeId = SqlUtil.longOf(area.get("store_id"));
        assertWritable(storeId);
        String name = checkName(body.get("areaName"), id, storeId);
        Integer sortNo = sortNo(body.get("sortNo"), storeId);
        List<Long> categoryIds = checkCategories(body.get("categoryIds"));
        jdbc.update("""
                UPDATE biz_area SET area_name = ?, sort = ?, category_ids = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ? AND store_id = ?
                """, name, sortNo, toJson(categoryIds), id, Ctx.tenantId(), storeId);
        return detail(id);
    }

    public void updateStatus(long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确");
        Map<String, Object> area = load(id);
        long storeId = SqlUtil.longOf(area.get("store_id"));
        assertWritable(storeId);
        if (status == 0) assertNoBlock(storeId, id, false);
        jdbc.update("UPDATE biz_area SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                status, id, Ctx.tenantId());
    }

    public void delete(long id) {
        Map<String, Object> area = load(id);
        long storeId = SqlUtil.longOf(area.get("store_id"));
        assertWritable(storeId);
        assertNoBlock(storeId, id, true);
        jdbc.update("UPDATE biz_area SET deleted_flag = 1, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                id, Ctx.tenantId());
    }

    public Map<String, Object> batchDelete(List<Long> ids) {
        List<Long> success = new ArrayList<>();
        List<Map<String, Object>> failures = new ArrayList<>();
        for (Long id : ids) {
            if (id == null || id <= 0) continue;
            String name = "";
            try {
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT area_name FROM biz_area WHERE id = ? AND tenant_id = ? AND deleted_flag = 0",
                        id, Ctx.tenantId());
                if (!rows.isEmpty()) name = SqlUtil.str(rows.get(0).get("area_name"));
                delete(id);
                success.add(id);
            } catch (BizException e) {
                Map<String, Object> fail = new LinkedHashMap<>();
                fail.put("id", String.valueOf(id));
                fail.put("areaName", name);
                fail.put("reason", e.getMessage());
                failures.add(fail);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successIds", success);
        out.put("successCount", success.size());
        out.put("failCount", failures.size());
        out.put("failures", failures);
        return out;
    }

    public List<Map<String, Object>> categoryTree() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, parent_id, category_name, category_type, status FROM prod_category
                WHERE tenant_id = ? AND deleted_flag = 0 ORDER BY sort, id
                """, Ctx.tenantId());
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) byId.put(SqlUtil.longOf(row.get("id")), row);
        Map<Long, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            long id = SqlUtil.longOf(row.get("id"));
            if (categoryHidden(id, byId)) continue;
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", id);
            node.put("name", row.get("category_name"));
            node.put("categoryType", SqlUtil.intOf(row.get("category_type"), 1));
            node.put("children", new ArrayList<Map<String, Object>>());
            nodes.put(id, node);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            long id = SqlUtil.longOf(row.get("id"));
            Map<String, Object> node = nodes.get(id);
            if (node == null) continue;
            Map<String, Object> parent = nodes.get(SqlUtil.longOf(row.get("parent_id")));
            if (parent == null) {
                out.add(node);
            } else {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(node);
            }
        }
        return out;
    }

    private boolean categoryHidden(long id, Map<Long, Map<String, Object>> byId) {
        Set<Long> seen = new HashSet<>();
        long cur = id;
        while (cur > 0 && seen.add(cur)) {
            Map<String, Object> row = byId.get(cur);
            if (row == null) return false;
            if (SqlUtil.intOf(row.get("status"), 1) != 1) return true;
            cur = SqlUtil.longOf(row.get("parent_id"));
        }
        return false;
    }

    private Map<String, Object> load(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM biz_area WHERE id = ? AND tenant_id = ? AND deleted_flag = 0", id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("区域不存在");
        Map<String, Object> area = rows.get(0);
        if (!Ctx.hasStore(SqlUtil.longOf(area.get("store_id")))) throw new BizException(403, "无权操作该门店");
        return area;
    }

    private Map<String, Object> view(Map<String, Object> row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(SqlUtil.longOf(row.get("id"))));
        m.put("storeId", SqlUtil.longOf(row.get("store_id")));
        m.put("areaName", row.get("area_name"));
        m.put("sortNo", SqlUtil.intOf(row.get("sort"), 0));
        m.put("status", SqlUtil.intOf(row.get("status"), 1));
        m.put("categoryIds", parseIds(row.get("category_ids")));
        m.put("createdAt", SqlUtil.normalize(row.get("created_at")));
        return m;
    }

    private String checkName(Object value, Long excludeId, long storeId) {
        String name = SqlUtil.str(value);
        if (name.isEmpty()) throw new BizException("请输入区域名称");
        int len = name.length();
        if (len < 2 || len > 20) throw new BizException("区域名称长度需为 2-20 个字");
        String sql = "SELECT COUNT(*) FROM biz_area WHERE tenant_id = ? AND store_id = ? AND area_name = ? AND deleted_flag = 0";
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), storeId, name));
        if (excludeId != null) {
            sql += " AND id <> ?";
            args.add(excludeId);
        }
        Long count = jdbc.queryForObject(sql, Long.class, args.toArray());
        if (count != null && count > 0) throw new BizException("该区域名称已存在");
        return name;
    }

    private Integer sortNo(Object value, long storeId) {
        if (value == null || String.valueOf(value).isBlank()) {
            Integer max = jdbc.queryForObject(
                    "SELECT COALESCE(MAX(sort), 0) FROM biz_area WHERE tenant_id = ? AND store_id = ? AND deleted_flag = 0",
                    Integer.class, Ctx.tenantId(), storeId);
            return (max == null ? 0 : max) + 1;
        }
        int sort = SqlUtil.intOf(value, 0);
        return Math.max(sort, 0);
    }

    private List<Long> checkCategories(Object value) {
        List<Long> ids = parseIds(value);
        if (ids.isEmpty()) return ids;
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.addAll(ids);
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM prod_category WHERE tenant_id = ? AND id IN (" + placeholders + ")",
                Long.class, args.toArray());
        if (count == null || count != ids.size()) throw new BizException("可售菜品分类不存在");
        return ids;
    }

    private void assertNoBlock(long storeId, long areaId, boolean forDelete) {
        Long tables = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_table
                WHERE tenant_id = ? AND store_id = ? AND area_id = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId(), storeId, areaId);
        long tableCount = tables == null ? 0 : tables;
        if (tableCount > 0) {
            throw new BizException("该区域下还有 " + tableCount + " 个桌台，请先移除桌台后再"
                    + (forDelete ? "删除" : "停用"));
        }
        Long orders = jdbc.queryForObject("""
                SELECT COUNT(*) FROM trade_order o JOIN biz_table t ON t.id = o.table_id
                WHERE o.tenant_id = ? AND o.store_id = ? AND t.area_id = ? AND o.status IN (1,2,3)
                """, Long.class, Ctx.tenantId(), storeId, areaId);
        Long sessions = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_table_session s JOIN biz_table t ON t.id = s.table_id
                WHERE s.tenant_id = ? AND s.store_id = ? AND t.area_id = ? AND s.status IN (1,2,3)
                """, Long.class, Ctx.tenantId(), storeId, areaId);
        long unpaid = (orders == null ? 0 : orders) + (sessions == null ? 0 : sessions);
        if (unpaid > 0) throw new BizException("该区域存在未结账订单");
    }

    private List<Long> parseIds(Object value) {
        List<Long> ids = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object o : list) addId(ids, o);
        } else if (value != null) {
            String text = String.valueOf(value).trim();
            if (text.startsWith("[")) text = text.substring(1);
            if (text.endsWith("]")) text = text.substring(0, text.length() - 1);
            if (!text.isBlank()) {
                for (String part : text.split(",")) addId(ids, part);
            }
        }
        return ids;
    }

    private void addId(List<Long> ids, Object value) {
        long id = SqlUtil.longOf(value == null ? null : String.valueOf(value).trim());
        if (id > 0 && !ids.contains(id)) ids.add(id);
    }

    private String toJson(List<Long> ids) {
        if (ids.isEmpty()) return "";
        StringJoiner joiner = new StringJoiner(",", "[", "]");
        for (Long id : ids) joiner.add(String.valueOf(id));
        return joiner.toString();
    }
}

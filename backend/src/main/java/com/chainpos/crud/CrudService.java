package com.chainpos.crud;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.PermissionService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CrudService {
    private final JdbcTemplate jdbc;
    private final IdGen idGen;
    private final PermissionService permissions;
    private Map<String, Object> conf = new LinkedHashMap<>();
    private final Map<String, List<Col>> colCache = new ConcurrentHashMap<>();

    public record Col(String field, String column, String label, String type, boolean nullable,
                      boolean readOnly, List<Map<String, Object>> options, String ref) {}

    public CrudService(JdbcTemplate jdbc, IdGen idGen, PermissionService permissions) {
        this.jdbc = jdbc;
        this.idGen = idGen;
        this.permissions = permissions;
    }

    @PostConstruct
    public void load() throws Exception {
        ObjectMapper om = new ObjectMapper();
        try (InputStream in = new ClassPathResource("meta/crud.json").getInputStream()) {
            conf = om.readValue(in, new TypeReference<>() {});
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(String key) {
        Object v = conf.get(key);
        return v instanceof Map ? (Map<String, Object>) v : Map.of();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> enumOf(String table, String field) {
        Map<String, Object> tableEnums = map("tableEnums");
        Object te = tableEnums.get(table);
        if (te instanceof Map<?, ?> m) {
            Object o = m.get(field);
            if (o instanceof List) return (List<Map<String, Object>>) o;
        }
        Object g = map("enums").get(field);
        return g instanceof List ? (List<Map<String, Object>>) g : List.of();
    }

    public List<Col> columns(String table) {
        List<Col> cached = colCache.get(table);
        if (cached != null) return cached;
        String schema = "information_schema";
        List<String[]> raw = jdbc.query("""
                SELECT column_name, data_type, is_nullable FROM information_schema.columns
                WHERE lower(table_name) = lower(?) ORDER BY ordinal_position
                """, (rs, rowNum) -> new String[]{rs.getString(1), rs.getString(2), rs.getString(3)}, table);
        if (raw.isEmpty()) throw new BizException("数据表不存在：" + table);
        Map<String, Object> labels = map("labels");
        Map<String, Object> tableLabels = map("tableLabels");
        Map<String, Object> refs = map("refs");
        Map<String, Object> readOnly = map("readOnlyFields");
        List<Col> cols = new ArrayList<>();
        for (String[] r : raw) {
            String column = r[0];
            String field = SqlUtil.camel(column);
            String type = typeOf(r[1]);
            String label = field;
            Object tl = tableLabels.get(table);
            if (tl instanceof Map<?, ?> tm && tm.get(field) != null) label = String.valueOf(tm.get(field));
            else if (labels.get(field) != null) label = String.valueOf(labels.get(field));
            boolean ro = Boolean.TRUE.equals(readOnly.get(field));
            String ref = refs.get(field) == null ? "" : String.valueOf(refs.get(field));
            List<Map<String, Object>> options = enumOf(table, field);
            cols.add(new Col(field, column, label, type, "YES".equalsIgnoreCase(r[2]), ro, options, ref));
        }
        colCache.put(table, cols);
        return cols;
    }

    private String typeOf(String dataType) {
        String t = dataType == null ? "" : dataType.toLowerCase();
        if (t.contains("bigint")) return "long";
        if (t.contains("int")) return "int";
        if (t.contains("decimal") || t.contains("numeric") || t.contains("double") || t.contains("float")) return "decimal";
        if (t.contains("date") && !t.contains("time")) return "date";
        if (t.contains("timestamp") || t.contains("datetime")) return "datetime";
        return "string";
    }

    private String permOf(String table) {
        Object v = map("perms").get(table);
        return v == null ? "" : String.valueOf(v);
    }

    private boolean allowed(String table) {
        Object v = conf.get("tables");
        return v instanceof List<?> list && list.contains(table);
    }

    private void check(String table) {
        if (!allowed(table)) throw new BizException("不支持的数据资源：" + table);
        String perm = permOf(table);
        if (!perm.isBlank() && !permissions.has(perm)) throw new BizException(403, "无权限：" + perm);
    }

    private void checkWritable(String table) {
        check(table);
        Object ro = map("readOnly").get(table);
        if (Boolean.TRUE.equals(ro)) throw new BizException("该资源不支持通用维护");
    }

    public Map<String, Object> meta(String table) {
        check(table);
        String label = table;
        Object tl = map("tableLabels").get(table);
        if (tl != null) label = String.valueOf(tl);
        boolean readOnly = map("readOnly").containsKey(table) && Boolean.TRUE.equals(map("readOnly").get(table));
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("resource", table);
        meta.put("label", label);
        meta.put("readOnly", readOnly);
        List<Map<String, Object>> cols = new ArrayList<>();
        for (Col c : columns(table)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("field", c.field());
            m.put("label", c.label());
            m.put("type", c.type());
            m.put("nullable", c.nullable());
            m.put("readOnly", c.readOnly());
            if (!c.options().isEmpty()) m.put("options", c.options());
            if (!c.ref().isBlank()) m.put("ref", c.ref());
            cols.add(m);
        }
        meta.put("columns", cols);
        return meta;
    }

    private boolean has(List<Col> cols, String field) {
        return cols.stream().anyMatch(c -> c.field().equals(field));
    }

    public Map<String, Object> page(String table, Map<String, String> params) {
        check(table);
        List<Col> cols = columns(table);
        int pageNum = Math.max(1, SqlUtil.intOf(params.get("pageNum"), 1));
        int pageSize = Math.min(200, Math.max(5, SqlUtil.intOf(params.get("pageSize"), 20)));
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        applyScope(table, cols, params, where, args);
        String keyword = params.get("keyword");
        if (keyword != null && !keyword.isBlank()) {
            List<String> search = new ArrayList<>();
            for (Col c : cols) {
                String f = c.field();
                if (f.toLowerCase().contains("name") || f.toLowerCase().contains("code")
                        || f.toLowerCase().contains("no") || f.equals("username") || f.equals("title")) {
                    search.add(c.column() + " LIKE ?");
                    args.add("%" + keyword.trim() + "%");
                }
            }
            if (!search.isEmpty()) where.append(" AND (").append(String.join(" OR ", search)).append(")");
        }
        for (Col c : cols) {
            if (c.options().isEmpty()) continue;
            String v = params.get(c.field());
            if (v != null && !v.isBlank()) {
                where.append(" AND ").append(c.column()).append(" = ?");
                args.add(toDb(c, v));
            }
        }
        String dateField = dateField(table, cols);
        String start = params.get("start");
        String end = params.get("end");
        if (dateField != null && start != null && !start.isBlank()) {
            where.append(" AND ").append(dateField).append(" >= ?");
            args.add(LocalDate.parse(start));
        }
        if (dateField != null && end != null && !end.isBlank()) {
            where.append(" AND ").append(dateField).append(" <= ?");
            args.add(LocalDate.parse(end));
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM " + table + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(pageSize);
        pageArgs.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM " + table + where + " ORDER BY id DESC LIMIT ? OFFSET ?", pageArgs.toArray());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("records", SqlUtil.camelRows(rows));
        out.put("pageNum", pageNum);
        out.put("pageSize", pageSize);
        return out;
    }

    private void applyScope(String table, List<Col> cols, Map<String, String> params, StringBuilder where, List<Object> args) {
        boolean hasTenant = has(cols, "tenantId");
        boolean hasStore = has(cols, "storeId");
        if (hasTenant && !Ctx.isPlatform()) {
            where.append(" AND tenant_id = ?");
            args.add(Ctx.tenantId());
        }
        if (has(cols, "deletedFlag")) where.append(" AND deleted_flag = 0");
        if (hasStore) {
            Long current = Ctx.currentStoreId();
            if (Ctx.user() != null && Ctx.user().isStoreScoped()) {
                List<Long> ids = Ctx.user().getStoreIds();
                if (ids.isEmpty()) {
                    where.append(" AND 1=0");
                } else {
                    where.append(" AND store_id IN (").append(String.join(",", Collections.nCopies(ids.size(), "?"))).append(")");
                    args.addAll(ids);
                }
            } else {
                String paramStore = params.get("storeId");
                if (paramStore != null && !paramStore.isBlank()) {
                    where.append(" AND store_id = ?");
                    args.add(SqlUtil.longOf(paramStore));
                } else if (current != null && current > 0 && !Ctx.isPlatform()) {
                    where.append(" AND store_id = ?");
                    args.add(current);
                }
            }
        }
    }

    private String dateField(String table, List<Col> cols) {
        for (String f : List.of("businessDate", "billDate", "createdAt")) {
            for (Col c : cols) {
                if (c.field().equals(f) && ("date".equals(c.type()) || "datetime".equals(c.type()))) return c.column();
            }
        }
        return null;
    }

    public List<Map<String, Object>> options(String table) {
        if (!allowed(table)) throw new BizException("不支持的数据资源：" + table);
        List<Col> cols = columns(table);
        String labelField = null, labelColumn = null;
        for (String f : List.of("name", "storeName", "dishName", "materialName", "roleName", "username", "tableName",
                "corpName", "supplierName", "warehouseName", "areaName", "categoryName", "promotionName", "memberName")) {
            for (Col c : cols) {
                if (c.field().equals(f)) {
                    labelField = f;
                    labelColumn = c.column();
                    break;
                }
            }
            if (labelColumn != null) break;
        }
        if (labelColumn == null) {
            for (Col c : cols) {
                if (c.column().endsWith("_name") || c.column().endsWith("_code")) {
                    labelField = c.field();
                    labelColumn = c.column();
                    break;
                }
            }
        }
        if (labelColumn == null) {
            labelColumn = "id";
            labelField = "id";
        }
        StringBuilder sql = new StringBuilder("SELECT id, " + labelColumn + " AS label");
        for (String extra : List.of("cost_price", "sale_price", "member_price", "store_id")) {
            if (cols.stream().anyMatch(c -> c.column().equals(extra))) sql.append(", ").append(extra);
        }
        sql.append(" FROM ").append(table).append(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        applyScope(table, cols, Map.of(), sql, args);
        sql.append(" ORDER BY id DESC LIMIT 300");
        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("value", SqlUtil.longOf(r.get("id")));
            m.put("label", r.get("label") == null ? String.valueOf(r.get("id")) : r.get("label"));
            if (r.containsKey("cost_price")) m.put("costPrice", r.get("cost_price"));
            if (r.containsKey("sale_price")) m.put("salePrice", r.get("sale_price"));
            if (r.containsKey("member_price")) m.put("memberPrice", r.get("member_price"));
            m.put("_labelField", labelField);
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> detail(String table, Long id) {
        check(table);
        List<Col> cols = columns(table);
        List<Map<String, Object>> rows = scopedById(table, cols, id);
        if (rows.isEmpty()) throw new BizException("记录不存在");
        return SqlUtil.camelRow(rows.get(0));
    }

    private List<Map<String, Object>> scopedById(String table, List<Col> cols, Long id) {
        StringBuilder where = new StringBuilder(" WHERE id = ?");
        List<Object> args = new ArrayList<>();
        args.add(id);
        if (has(cols, "tenantId") && !Ctx.isPlatform()) {
            where.append(" AND tenant_id = ?");
            args.add(Ctx.tenantId());
        }
        if (has(cols, "storeId") && Ctx.user() != null) {
            if (Ctx.user().isStoreScoped() && !Ctx.user().getStoreIds().isEmpty()) {
                List<Long> ids = Ctx.user().getStoreIds();
                where.append(" AND store_id IN (").append(String.join(",", Collections.nCopies(ids.size(), "?"))).append(")");
                args.addAll(ids);
            }
        }
        return jdbc.queryForList("SELECT * FROM " + table + where, args.toArray());
    }

    @Transactional
    public Map<String, Object> create(String table, Map<String, Object> body) {
        checkWritable(table);
        List<Col> cols = columns(table);
        Map<String, Object> values = new LinkedHashMap<>();
        for (Col c : cols) {
            if (c.readOnly() || c.field().equals("id") || c.field().equals("tenantId")
                    || c.field().equals("createdAt") || c.field().equals("updatedAt") || c.field().equals("deletedFlag")) continue;
            if (body.containsKey(c.field())) values.put(c.column(), toDb(c, body.get(c.field())));
        }
        long id = idGen.next();
        values.put("id", id);
        if (has(cols, "tenantId")) values.put("tenant_id", Ctx.isPlatform() ? SqlUtil.longOf(body.get("tenantId")) : Ctx.tenantId());
        if (has(cols, "storeId")) {
            long store = SqlUtil.longOf(body.get("storeId"));
            if (store == 0) store = Ctx.currentStoreId();
            values.put("store_id", store);
        }
        if (has(cols, "createdAt")) values.put("created_at", LocalDateTime.now());
        if (has(cols, "updatedAt")) values.put("updated_at", LocalDateTime.now());
        if (has(cols, "deletedFlag")) values.put("deleted_flag", 0);
        String columns = String.join(",", values.keySet());
        String marks = String.join(",", Collections.nCopies(values.size(), "?"));
        jdbc.update("INSERT INTO " + table + " (" + columns + ") VALUES (" + marks + ")", values.values().toArray());
        return detail(table, id);
    }

    @Transactional
    public Map<String, Object> update(String table, Long id, Map<String, Object> body) {
        checkWritable(table);
        List<Col> cols = columns(table);
        Map<String, Object> values = new LinkedHashMap<>();
        for (Col c : cols) {
            if (c.readOnly() || c.field().equals("id") || c.field().equals("tenantId")
                    || c.field().equals("createdAt") || c.field().equals("updatedAt")) continue;
            if (body.containsKey(c.field())) values.put(c.column(), toDb(c, body.get(c.field())));
        }
        if (has(cols, "updatedAt")) values.put("updated_at", LocalDateTime.now());
        if (values.isEmpty()) throw new BizException("没有需要更新的字段");
        List<Object> args = new ArrayList<>(values.values());
        args.add(id);
        StringBuilder sql = new StringBuilder("UPDATE " + table + " SET ");
        List<String> sets = new ArrayList<>();
        for (String col : values.keySet()) sets.add(col + " = ?");
        sql.append(String.join(",", sets)).append(" WHERE id = ?");
        if (has(cols, "tenantId") && !Ctx.isPlatform()) {
            sql.append(" AND tenant_id = ?");
            args.add(Ctx.tenantId());
        }
        jdbc.update(sql.toString(), args.toArray());
        return detail(table, id);
    }

    @Transactional
    public void delete(String table, Long id) {
        checkWritable(table);
        List<Col> cols = columns(table);
        List<Object> args = new ArrayList<>();
        args.add(id);
        String sql;
        if (has(cols, "deletedFlag")) {
            sql = "UPDATE " + table + " SET deleted_flag = 1";
            if (has(cols, "updatedAt")) sql += ", updated_at = CURRENT_TIMESTAMP";
            sql += " WHERE id = ?";
        } else {
            sql = "DELETE FROM " + table + " WHERE id = ?";
        }
        if (has(cols, "tenantId") && !Ctx.isPlatform()) {
            sql += " AND tenant_id = ?";
            args.add(Ctx.tenantId());
        }
        jdbc.update(sql, args.toArray());
    }

    private Object toDb(Col c, Object v) {
        if (v == null || "".equals(v)) return null;
        return switch (c.type()) {
            case "long", "int" -> SqlUtil.longOf(v);
            case "decimal" -> new BigDecimal(String.valueOf(v));
            case "date" -> LocalDate.parse(String.valueOf(v).substring(0, 10));
            case "datetime" -> {
                String s = String.valueOf(v);
                yield s.length() <= 10 ? LocalDate.parse(s).atStartOfDay() : LocalDateTime.parse(s.replace(" ", "T"));
            }
            default -> String.valueOf(v);
        };
    }
}

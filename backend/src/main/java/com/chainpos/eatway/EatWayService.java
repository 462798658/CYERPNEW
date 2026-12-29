package com.chainpos.eatway;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 一菜多吃设置：吃法分组 + 吃法字典（加价类型、加价金额、出品档口）。
 * 门店归属：store_id=0 为总部下发（门店只读、全店可见），store_id>0 为门店自建、仅本店可见。
 * 菜品与吃法的关联、点餐端选择与加价计算、厨打路由不在本模块范围。
 */
@Service
public class EatWayService {
    private static final int MAX_NAME_LENGTH = 20;
    private static final Set<String> ADD_TYPES = Set.of("none", "whole", "quantity");

    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public EatWayService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    // ==================== 吃法分组 ====================

    public List<Map<String, Object>> groups(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        int status = SqlUtil.intOf(q.get("status"), -1);
        StringBuilder sql = new StringBuilder("""
                SELECT g.*, (SELECT COUNT(*) FROM eat_way e WHERE e.tenant_id = g.tenant_id
                    AND e.group_id = g.id AND e.deleted_flag = 0) AS eat_way_count
                FROM eat_way_group g WHERE g.tenant_id = ? AND g.deleted_flag = 0
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            sql.append(" AND g.store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            sql.append(" AND g.store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (status >= 0) {
            sql.append(" AND g.status = ?");
            args.add(status);
        }
        sql.append(" ORDER BY g.sort_no, g.id");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            long storeId = SqlUtil.longOf(r.get("store_id"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("storeId", storeId);
            m.put("storeName", storeId <= 0 ? "" : storeName(storeId));
            m.put("groupName", r.get("group_name"));
            m.put("sortNo", SqlUtil.intOf(r.get("sort_no"), 0));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            m.put("eatWayCount", SqlUtil.intOf(r.get("eat_way_count"), 0));
            m.put("readOnly", readOnly(storeId));
            out.add(m);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> createGroup(Map<String, Object> body) {
        long storeId = targetStore(body);
        String name = checkName(body.get("groupName"), "吃法分组名称");
        assertGroupUnique(name, storeId, null);
        int sortNo = checkSortNo(body.get("sortNo"));
        if (sortNo < 0) sortNo = nextGroupSort(storeId);
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO eat_way_group (id, tenant_id, store_id, group_name, sort_no, status, created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?)
                """, id, Ctx.tenantId(), storeId, name, sortNo, 1, Ctx.userId(), Ctx.userId());
        return groupRow(id);
    }

    @Transactional
    public Map<String, Object> updateGroup(long id, Map<String, Object> body) {
        Map<String, Object> row = loadGroup(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        String name = checkName(body.get("groupName"), "吃法分组名称");
        assertGroupUnique(name, SqlUtil.longOf(row.get("store_id")), id);
        int sortNo = checkSortNo(body.get("sortNo"));
        if (sortNo < 0) sortNo = SqlUtil.intOf(row.get("sort_no"), 0);
        jdbc.update("""
                UPDATE eat_way_group SET group_name = ?, sort_no = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """, name, sortNo, Ctx.userId(), id, Ctx.tenantId());
        return groupRow(id);
    }

    @Transactional
    public void deleteGroup(long id) {
        Map<String, Object> row = loadGroup(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        int count = eatWayCountOfGroup(id);
        if (count > 0) throw new BizException("该分组下还有 " + count + " 个吃法，请先删除或转移后再删除分组");
        jdbc.update("UPDATE eat_way_group SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
    }

    @Transactional
    public void sortGroups(List<Object> ids) {
        int sort = 1;
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            Map<String, Object> row = loadGroup(id);
            assertWritable(SqlUtil.longOf(row.get("store_id")));
            jdbc.update("UPDATE eat_way_group SET sort_no = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", sort++, Ctx.userId(), id, Ctx.tenantId());
        }
    }

    // ==================== 吃法列表 ====================

    public Map<String, Object> list(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        long groupId = SqlUtil.longOf(q.get("groupId"));
        int status = SqlUtil.intOf(q.get("status"), 1);
        String keyword = SqlUtil.str(q.get("keyword"));
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        StringBuilder where = new StringBuilder(" WHERE e.tenant_id = ? AND e.deleted_flag = 0 AND g.deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            where.append(" AND e.store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            where.append(" AND e.store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (groupId > 0) {
            where.append(" AND e.group_id = ?");
            args.add(groupId);
        }
        if (status >= 0) {
            where.append(" AND e.status = ?");
            args.add(status);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND e.eat_way_name LIKE ?");
            args.add("%" + keyword + "%");
        }
        String from = " FROM eat_way e JOIN eat_way_group g ON g.id = e.group_id AND g.tenant_id = e.tenant_id"
                + " LEFT JOIN biz_output_station s ON s.id = e.output_station_id AND s.tenant_id = e.tenant_id" + where;
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + from, Long.class, args.toArray());

        String orderBy = orderBy(SqlUtil.str(q.get("sortField")), SqlUtil.str(q.get("sortOrder")).toLowerCase());
        if (orderBy.isEmpty()) {
            orderBy = groupId > 0 ? "e.sort_no, e.id" : "e.global_sort, e.id";
        }
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT e.*, g.group_name " + from
                + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?", pageArgs.toArray());

        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) records.add(rowView(r));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        return out;
    }

    private String orderBy(String field, String order) {
        String column = switch (field) {
            case "eatWayName" -> "e.eat_way_name";
            case "groupName" -> "g.group_name";
            case "addType" -> "e.add_type";
            case "addAmount" -> "e.add_amount";
            case "stationName" -> "s.station_name";
            case "status" -> "e.status";
            default -> "";
        };
        if (column.isEmpty()) return "";
        if (!"asc".equals(order) && !"desc".equals(order)) return "";
        String direction = "desc".equals(order) ? "DESC" : "ASC";
        return column + " " + direction + ", e.id";
    }

    /** 业务下拉：仅启用，供菜品资料 / 点餐端选择 */
    public List<Map<String, Object>> options(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        long groupId = SqlUtil.longOf(q.get("groupId"));
        String keyword = SqlUtil.str(q.get("keyword"));
        StringBuilder sql = new StringBuilder("""
                SELECT e.id, e.eat_way_name, e.add_type, e.add_amount, e.output_station_id, e.group_id,
                       g.group_name, s.station_name
                FROM eat_way e
                JOIN eat_way_group g ON g.id = e.group_id AND g.tenant_id = e.tenant_id AND g.deleted_flag = 0
                LEFT JOIN biz_output_station s ON s.id = e.output_station_id AND s.tenant_id = e.tenant_id
                WHERE e.tenant_id = ? AND e.deleted_flag = 0 AND e.status = 1 AND g.status = 1
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            sql.append(" AND e.store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            sql.append(" AND e.store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (groupId > 0) {
            sql.append(" AND e.group_id = ?");
            args.add(groupId);
        }
        if (!keyword.isEmpty()) {
            sql.append(" AND e.eat_way_name LIKE ?");
            args.add("%" + keyword + "%");
        }
        sql.append(" ORDER BY g.sort_no, e.sort_no, e.id");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            String name = SqlUtil.str(r.get("eat_way_name"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("eatWayName", name);
            m.put("label", name);
            m.put("value", name);
            m.put("groupId", String.valueOf(SqlUtil.longOf(r.get("group_id"))));
            m.put("groupName", r.get("group_name"));
            m.put("addType", SqlUtil.str(r.get("add_type")));
            m.put("addAmount", r.get("add_amount"));
            m.put("outputStationId", String.valueOf(SqlUtil.longOf(r.get("output_station_id"))));
            m.put("stationName", SqlUtil.str(r.get("station_name")));
            out.add(m);
        }
        return out;
    }

    // ==================== 吃法维护 ====================

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        long storeId = targetStore(body);
        long groupId = requireGroup(body.get("groupId"), true);
        String name = checkName(body.get("eatWayName"), "吃法名称");
        assertEatWayUnique(name, groupId, null);
        String addType = checkAddType(body.get("addType"));
        BigDecimal amount = checkAmount(addType, body.get("addAmount"));
        long stationId = checkStation(body.get("outputStationId"));
        int sortNo = checkSortNo(body.get("sortNo"));
        if (sortNo < 0) sortNo = nextGroupWaySort(groupId);
        int globalSort = nextGlobalSort(storeId);
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO eat_way (id, tenant_id, store_id, group_id, eat_way_name, add_type, add_amount,
                    output_station_id, sort_no, global_sort, status, created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, id, Ctx.tenantId(), storeId, groupId, name, addType, amount, stationId,
                sortNo, globalSort, 1, Ctx.userId(), Ctx.userId());
        return detail(id);
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        long oldGroupId = SqlUtil.longOf(row.get("group_id"));
        long groupId = requireGroup(body.get("groupId"), oldGroupId != SqlUtil.longOf(body.get("groupId")));
        String name = checkName(body.get("eatWayName"), "吃法名称");
        assertEatWayUnique(name, groupId, id);
        String addType = checkAddType(body.get("addType"));
        BigDecimal amount = checkAmount(addType, body.get("addAmount"));
        long stationId = checkStation(body.get("outputStationId"));
        int sortNo = checkSortNo(body.get("sortNo"));
        if (sortNo < 0) sortNo = SqlUtil.intOf(row.get("sort_no"), 0);
        jdbc.update("""
                UPDATE eat_way SET group_id = ?, eat_way_name = ?, add_type = ?, add_amount = ?,
                    output_station_id = ?, sort_no = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """, groupId, name, addType, amount, stationId, sortNo, Ctx.userId(), id, Ctx.tenantId());
        return detail(id);
    }

    @Transactional
    public Map<String, Object> updateStatus(long id, Integer status) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确，仅支持启用/停用");
        jdbc.update("UPDATE eat_way SET status = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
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
        jdbc.update("UPDATE eat_way SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
    }

    @Transactional
    public Map<String, Object> batchDelete(List<Object> ids) {
        List<Long> deletable = new ArrayList<>();
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            Map<String, Object> row = load(id);
            assertWritable(SqlUtil.longOf(row.get("store_id")));
            deletable.add(id);
        }
        for (Long id : deletable) {
            jdbc.update("UPDATE eat_way SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", deletable.size());
        out.put("failCount", 0);
        out.put("failures", new ArrayList<>());
        return out;
    }

    /** 全部吃法排序 */
    @Transactional
    public void sortGlobal(List<Object> ids) {
        int sort = 1;
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            Map<String, Object> row = load(id);
            assertWritable(SqlUtil.longOf(row.get("store_id")));
            jdbc.update("UPDATE eat_way SET global_sort = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", sort++, Ctx.userId(), id, Ctx.tenantId());
        }
    }

    /** 组内吃法排序 */
    @Transactional
    public void sortInGroup(long groupId, List<Object> ids) {
        loadGroup(groupId);
        int sort = 1;
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            Map<String, Object> row = load(id);
            assertWritable(SqlUtil.longOf(row.get("store_id")));
            if (SqlUtil.longOf(row.get("group_id")) != groupId) {
                throw new BizException("吃法「" + SqlUtil.str(row.get("eat_way_name")) + "」不属于当前分组");
            }
            jdbc.update("UPDATE eat_way SET sort_no = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", sort++, Ctx.userId(), id, Ctx.tenantId());
        }
    }

    // ==================== 出品档口 ====================

    public List<Map<String, Object>> stationOptions(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        StringBuilder sql = new StringBuilder("""
                SELECT id, station_name FROM biz_output_station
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
        sql.append(" ORDER BY store_id, id");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("label", r.get("station_name"));
            m.put("value", r.get("station_name"));
            out.add(m);
        }
        return out;
    }

    // ==================== 校验与工具 ====================

    private Map<String, Object> rowView(Map<String, Object> r) {
        long id = SqlUtil.longOf(r.get("id"));
        long storeId = SqlUtil.longOf(r.get("store_id"));
        long stationId = SqlUtil.longOf(r.get("output_station_id"));
        String addType = SqlUtil.str(r.get("add_type"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("storeId", storeId);
        m.put("storeName", storeId <= 0 ? "" : storeName(storeId));
        m.put("groupId", String.valueOf(SqlUtil.longOf(r.get("group_id"))));
        m.put("groupName", r.get("group_name"));
        m.put("eatWayName", r.get("eat_way_name"));
        m.put("addType", addType.isEmpty() ? "none" : addType);
        m.put("addTypeName", addTypeName(addType));
        m.put("addAmount", r.get("add_amount"));
        m.put("outputStationId", String.valueOf(stationId));
        m.put("stationName", stationId <= 0 ? "" : stationName(stationId));
        m.put("sortNo", SqlUtil.intOf(r.get("sort_no"), 0));
        m.put("globalSort", SqlUtil.intOf(r.get("global_sort"), 0));
        m.put("status", SqlUtil.intOf(r.get("status"), 1));
        m.put("readOnly", readOnly(storeId));
        m.put("updatedAt", r.get("updated_at"));
        return m;
    }

    private Map<String, Object> detail(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT e.*, g.group_name FROM eat_way e
                JOIN eat_way_group g ON g.id = e.group_id AND g.tenant_id = e.tenant_id
                WHERE e.id = ? AND e.tenant_id = ? AND e.deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("吃法不存在或已删除");
        return rowView(rows.get(0));
    }

    private Map<String, Object> groupRow(long id) {
        Map<String, Object> row = loadGroup(id);
        long storeId = SqlUtil.longOf(row.get("store_id"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("storeId", storeId);
        m.put("groupName", row.get("group_name"));
        m.put("sortNo", SqlUtil.intOf(row.get("sort_no"), 0));
        m.put("status", SqlUtil.intOf(row.get("status"), 1));
        m.put("eatWayCount", eatWayCountOfGroup(id));
        m.put("readOnly", readOnly(storeId));
        return m;
    }

    private static String addTypeName(String type) {
        return switch (type) {
            case "whole" -> "整份加";
            case "quantity" -> "按数量加";
            default -> "不加";
        };
    }

    private long requireGroup(Object raw, boolean mustEnabled) {
        long groupId = SqlUtil.longOf(raw);
        if (groupId <= 0) throw new BizException("请选择吃法分组");
        Map<String, Object> row = loadGroup(groupId);
        if (mustEnabled && SqlUtil.intOf(row.get("status"), 1) != 1) {
            throw new BizException("所选吃法分组已停用，请先启用或选择其他分组");
        }
        return groupId;
    }

    private String checkName(Object raw, String label) {
        String name = SqlUtil.str(raw);
        if (name.isEmpty()) throw new BizException("请填写" + label);
        if (name.length() > MAX_NAME_LENGTH) throw new BizException(label + "最多 " + MAX_NAME_LENGTH + " 个字");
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

    private String checkAddType(Object raw) {
        String type = SqlUtil.str(raw);
        if (type.isEmpty()) return "none";
        if (!ADD_TYPES.contains(type)) throw new BizException("加价类型不正确，仅支持不加 / 整份加 / 按数量加");
        return type;
    }

    private BigDecimal checkAmount(String addType, Object raw) {
        if ("none".equals(addType)) return BigDecimal.ZERO.setScale(2);
        BigDecimal amount = SqlUtil.dec(raw, null);
        if (amount == null) throw new BizException("请填写加价金额");
        if (amount.compareTo(BigDecimal.ZERO) <= 0) throw new BizException("加价金额必须大于 0");
        if (amount.stripTrailingZeros().scale() > 2) throw new BizException("加价金额最多保留两位小数");
        return amount.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private long checkStation(Object raw) {
        long stationId = SqlUtil.longOf(raw);
        if (stationId <= 0) return 0L;
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM biz_output_station WHERE id = ? AND tenant_id = ? AND deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(stationId);
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            sql.append(" AND store_id IN (0, ?)");
            args.add(requireStore());
        }
        Long count = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        if (count == null || count == 0) throw new BizException("出品档口不存在");
        return stationId;
    }

    private void assertGroupUnique(String name, long storeId, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM eat_way_group WHERE tenant_id = ? AND store_id = ? AND group_name = ? "
                + "AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name, excludeId);
        if (count != null && count > 0) throw new BizException("吃法分组名称已存在");
    }

    private void assertEatWayUnique(String name, long groupId, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM eat_way WHERE tenant_id = ? AND group_id = ? AND eat_way_name = ? "
                + "AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), groupId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), groupId, name, excludeId);
        if (count != null && count > 0) throw new BizException("该分组下已存在同名吃法");
    }

    private int nextGroupSort(long storeId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(sort_no), 0) FROM eat_way_group
                WHERE tenant_id = ? AND deleted_flag = 0 AND store_id IN (0, ?)
                """, Integer.class, Ctx.tenantId(), storeId);
        return (max == null ? 0 : max) + 1;
    }

    private int nextGroupWaySort(long groupId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(sort_no), 0) FROM eat_way
                WHERE tenant_id = ? AND group_id = ? AND deleted_flag = 0
                """, Integer.class, Ctx.tenantId(), groupId);
        return (max == null ? 0 : max) + 1;
    }

    private int nextGlobalSort(long storeId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(global_sort), 0) FROM eat_way
                WHERE tenant_id = ? AND deleted_flag = 0 AND store_id IN (0, ?)
                """, Integer.class, Ctx.tenantId(), storeId);
        return (max == null ? 0 : max) + 1;
    }

    private int eatWayCountOfGroup(long groupId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM eat_way WHERE tenant_id = ? AND group_id = ? AND deleted_flag = 0
                """, Integer.class, Ctx.tenantId(), groupId);
        return count == null ? 0 : count;
    }

    private String stationName(long stationId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT station_name FROM biz_output_station WHERE id = ? AND tenant_id = ?",
                stationId, Ctx.tenantId());
        return rows.isEmpty() ? "" : SqlUtil.str(rows.get(0).get("station_name"));
    }

    private String storeName(long storeId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT store_name FROM sys_store WHERE id = ? AND tenant_id = ?", storeId, Ctx.tenantId());
        return rows.isEmpty() ? "门店" : SqlUtil.str(rows.get(0).get("store_name"));
    }

    private Map<String, Object> load(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM eat_way WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("吃法不存在或已删除");
        return rows.get(0);
    }

    private Map<String, Object> loadGroup(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM eat_way_group WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("吃法分组不存在或已删除");
        return rows.get(0);
    }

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

    private void assertWritable(long storeId) {
        if (storeScoped() && storeId != requireStore()) {
            throw new BizException("总部下发的一菜多吃数据门店仅可查看");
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

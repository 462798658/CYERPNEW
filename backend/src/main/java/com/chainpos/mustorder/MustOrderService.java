package com.chainpos.mustorder;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 必点菜设置：必点方案（渠道模式、活动时间、桌台区域、必点类型与规则、校验时机）+ 固定菜品明细。
 * 门店归属：store_id=0 为总部下发（门店只读、全店生效），store_id>0 为门店自建、仅本店可见。
 * 业务状态按「启用状态 + 活动时间」实时计算；点餐端校验与拦截不在本模块范围。
 */
@Service
public class MustOrderService {
    private static final int MAX_NAME_LENGTH = 50;

    /** 活动渠道与点餐模式（顺序即前端展示顺序） */
    private static final Map<String, String> CHANNEL_NAMES = new LinkedHashMap<>();
    private static final Map<String, String> MODE_NAMES = new LinkedHashMap<>();
    private static final Map<String, List<String>> CHANNEL_MODES = new LinkedHashMap<>();
    private static final Set<String> VALID_CODES = new LinkedHashSet<>();

    static {
        CHANNEL_NAMES.put("POS", "收银POS");
        CHANNEL_NAMES.put("SCAN", "扫码点餐");
        CHANNEL_NAMES.put("STAFF", "员工端");
        CHANNEL_NAMES.put("TABLET", "平板端");
        MODE_NAMES.put("DINE_IN", "正餐");
        MODE_NAMES.put("FAST_FOOD", "快餐");
        MODE_NAMES.put("TAKEOUT", "外卖");
        for (String channel : CHANNEL_NAMES.keySet()) {
            List<String> modes = switch (channel) {
                case "SCAN" -> List.of("DINE_IN", "FAST_FOOD", "TAKEOUT");
                default -> List.of("DINE_IN", "FAST_FOOD");
            };
            CHANNEL_MODES.put(channel, modes);
            for (String mode : modes) VALID_CODES.add(channel + "_" + mode);
        }
    }

    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public MustOrderService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    /** 渠道模式字典，供前端渲染勾选项 */
    public List<Map<String, Object>> channels() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, String> entry : CHANNEL_NAMES.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", entry.getKey());
            m.put("name", entry.getValue());
            List<Map<String, Object>> modes = new ArrayList<>();
            for (String mode : CHANNEL_MODES.get(entry.getKey())) {
                Map<String, Object> mm = new LinkedHashMap<>();
                mm.put("code", mode);
                mm.put("name", MODE_NAMES.get(mode));
                mm.put("value", entry.getKey() + "_" + mode);
                modes.add(mm);
            }
            m.put("modes", modes);
            out.add(m);
        }
        return out;
    }

    // ==================== 列表 ====================

    public Map<String, Object> list(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        String keyword = SqlUtil.str(q.get("keyword"));
        int status = SqlUtil.intOf(q.get("status"), 2);
        LocalDate dateFrom = dateOf(q.get("dateFrom"), LocalDate.now());
        LocalDate dateTo = dateOf(q.get("dateTo"), dateFrom);
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        StringBuilder where = new StringBuilder(" WHERE p.tenant_id = ? AND p.deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            where.append(" AND p.store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            where.append(" AND p.store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND p.plan_name LIKE ?");
            args.add("%" + keyword + "%");
        }
        // 时间筛选：按有效期交集，长期有效方案恒命中
        where.append(" AND (p.time_type = 1 OR (p.start_at <= ? AND p.end_at >= ?))");
        args.add(Timestamp.valueOf(dateTo.atTime(23, 59, 59)));
        args.add(Timestamp.valueOf(dateFrom.atStartOfDay()));

        String statusCase = """
                CASE WHEN p.status = 0 THEN 3
                     WHEN p.time_type = 1 THEN 2
                     WHEN CURRENT_TIMESTAMP < p.start_at THEN 1
                     WHEN CURRENT_TIMESTAMP > p.end_at THEN 4
                     ELSE 2 END
                """;
        if (status >= 1 && status <= 4) {
            where.append(" AND ").append(statusCase).append(" = ?");
            args.add(status);
        }

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM must_order_plan p" + where, Long.class, args.toArray());
        String orderBy = orderBy(SqlUtil.str(q.get("sortField")), SqlUtil.str(q.get("sortOrder")).toLowerCase(), statusCase);
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT p.*, s.store_name, " + statusCase + " AS biz_status FROM must_order_plan p "
                        + "LEFT JOIN sys_store s ON s.id = p.store_id" + where
                        + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?", pageArgs.toArray());

        Map<Long, List<Map<String, Object>>> dishMap = dishesOf(rows);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            records.add(rowView(r, dishMap.get(SqlUtil.longOf(r.get("id")))));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        out.put("scopeStoreId", scopeStore);
        return out;
    }

    private String orderBy(String field, String order, String statusCase) {
        if ("time".equals(field)) {
            boolean desc = "desc".equals(order);
            return "p.time_type " + (desc ? "DESC" : "ASC") + ", p.start_at " + (desc ? "DESC" : "ASC") + ", p.id";
        }
        String column = switch (field) {
            case "planName" -> "p.plan_name";
            case "channels" -> "p.channels";
            case "dishSummary" -> "(SELECT d.dish_name FROM must_order_plan_dish d "
                    + "WHERE d.plan_id = p.id AND d.tenant_id = p.tenant_id ORDER BY d.sort_no, d.id LIMIT 1)";
            case "orderType" -> "p.order_type";
            case "ruleType" -> "p.rule_type";
            case "status" -> statusCase;
            default -> "";
        };
        if (column.isEmpty() || (!"asc".equals(order) && !"desc".equals(order))) return "p.id";
        String direction = "desc".equals(order) ? "DESC" : "ASC";
        return column + " " + direction + ", p.id";
    }

    private Map<Long, List<Map<String, Object>>> dishesOf(List<Map<String, Object>> plans) {
        Map<Long, List<Map<String, Object>>> out = new HashMap<>();
        if (plans.isEmpty()) return out;
        List<Object> ids = new ArrayList<>();
        for (Map<String, Object> p : plans) ids.add(SqlUtil.longOf(p.get("id")));
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.addAll(ids);
        for (Map<String, Object> r : jdbc.queryForList("SELECT * FROM must_order_plan_dish WHERE tenant_id = ? "
                + "AND plan_id IN (" + placeholders(ids.size()) + ") ORDER BY sort_no, id", args.toArray())) {
            long planId = SqlUtil.longOf(r.get("plan_id"));
            out.computeIfAbsent(planId, k -> new ArrayList<>()).add(dishRow(r));
        }
        return out;
    }

    private Map<String, Object> rowView(Map<String, Object> r, List<Map<String, Object>> dishes) {
        long id = SqlUtil.longOf(r.get("id"));
        long storeId = SqlUtil.longOf(r.get("store_id"));
        int timeType = SqlUtil.intOf(r.get("time_type"), 1);
        int orderType = SqlUtil.intOf(r.get("order_type"), 1);
        int bizStatus = SqlUtil.intOf(r.get("biz_status"), 2);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("storeId", storeId);
        m.put("storeName", storeId <= 0 ? "全部门店" : SqlUtil.str(r.get("store_name")));
        m.put("planName", r.get("plan_name"));
        Map<String, Object> channels = channelView(SqlUtil.str(r.get("channels")));
        m.put("channels", channels.get("codes"));
        m.put("channelsText", channels.get("text"));
        m.put("timeType", timeType);
        m.put("startAt", r.get("start_at"));
        m.put("endAt", r.get("end_at"));
        m.put("timeText", timeType == 1 ? "长期有效"
                : datePart(r.get("start_at")) + " ~ " + datePart(r.get("end_at")));
        m.put("allArea", SqlUtil.intOf(r.get("all_area"), 1));
        m.put("areaIds", splitIds(SqlUtil.str(r.get("area_ids"))));
        m.put("areaText", SqlUtil.intOf(r.get("all_area"), 1) == 1 ? "全部区域" : areaText(SqlUtil.str(r.get("area_ids"))));
        m.put("orderType", orderType);
        m.put("orderTypeName", orderType == 1 ? "每人必点一份" : "每笔订单必点一份");
        m.put("ruleType", SqlUtil.intOf(r.get("rule_type"), 1));
        m.put("ruleTypeName", "固定菜品");
        m.put("checkOrder", SqlUtil.intOf(r.get("check_order"), 1));
        m.put("checkSettle", SqlUtil.intOf(r.get("check_settle"), 0));
        List<Map<String, Object>> list = dishes == null ? new ArrayList<>() : dishes;
        m.put("dishes", list);
        m.put("dishSummary", dishSummary(list));
        m.put("status", SqlUtil.intOf(r.get("status"), 1));
        m.put("bizStatus", bizStatus);
        m.put("bizStatusName", bizStatusName(bizStatus));
        m.put("readOnly", readOnly(storeId));
        m.put("updatedAt", r.get("updated_at"));
        return m;
    }

    private static String datePart(Object value) {
        String text = SqlUtil.str(value);
        return text.length() >= 10 ? text.substring(0, 10) : text;
    }

    private static String bizStatusName(int status) {
        return switch (status) {
            case 1 -> "未开始";
            case 2 -> "进行中";
            case 3 -> "已停止";
            default -> "已过期";
        };
    }

    private static String dishSummary(List<Map<String, Object>> dishes) {
        if (dishes.isEmpty()) return "-";
        String first = SqlUtil.str(dishes.get(0).get("dishName"));
        return dishes.size() == 1 ? first : first + " 等 " + dishes.size() + " 个";
    }

    private static Map<String, Object> dishRow(Map<String, Object> r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
        m.put("dishId", String.valueOf(SqlUtil.longOf(r.get("dish_id"))));
        m.put("dishName", r.get("dish_name"));
        m.put("unitName", SqlUtil.str(r.get("unit_name")));
        m.put("specSummary", SqlUtil.str(r.get("spec_summary")));
        m.put("qty", r.get("qty"));
        return m;
    }

    private Map<String, Object> channelView(String raw) {
        List<String> codes = splitIds(raw);
        StringBuilder text = new StringBuilder();
        for (String channel : CHANNEL_NAMES.keySet()) {
            List<String> modes = new ArrayList<>();
            for (String mode : CHANNEL_MODES.get(channel)) {
                if (codes.contains(channel + "_" + mode)) modes.add(MODE_NAMES.get(mode));
            }
            if (modes.isEmpty()) continue;
            if (text.length() > 0) text.append("、");
            text.append(CHANNEL_NAMES.get(channel)).append("（").append(String.join("/", modes)).append("）");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("codes", codes);
        out.put("text", text.toString());
        return out;
    }

    private String areaText(String raw) {
        List<String> ids = splitIds(raw);
        if (ids.isEmpty()) return "全部区域";
        List<String> names = new ArrayList<>();
        for (String id : ids) {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT area_name FROM biz_area WHERE id = ? AND tenant_id = ?", Long.valueOf(id), Ctx.tenantId());
            if (!rows.isEmpty()) names.add(SqlUtil.str(rows.get(0).get("area_name")));
        }
        return names.isEmpty() ? "全部区域" : String.join("、", names);
    }

    // ==================== 详情 / 保存 ====================

    public Map<String, Object> detail(long id) {
        Map<String, Object> plan = load(id);
        List<Map<String, Object>> dishes = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT * FROM must_order_plan_dish WHERE tenant_id = ? AND plan_id = ? ORDER BY sort_no, id",
                Ctx.tenantId(), id)) {
            dishes.add(dishRow(r));
        }
        Map<String, Object> extra = new LinkedHashMap<>(plan);
        extra.put("store_name", SqlUtil.longOf(plan.get("store_id")) <= 0
                ? "全部门店" : storeName(SqlUtil.longOf(plan.get("store_id"))));
        extra.put("biz_status", bizStatusOf(plan));
        return rowView(extra, dishes);
    }

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        long storeId = targetStore(body);
        String name = checkName(body.get("planName"));
        assertNameUnique(name, storeId, null);
        String channels = checkChannels(body.get("channels"));
        int timeType = checkTimeType(body.get("timeType"));
        Timestamp startAt = null;
        Timestamp endAt = null;
        if (timeType == 2) {
            startAt = checkDateTime(body.get("startAt"), "请选择开始时间");
            endAt = checkDateTime(body.get("endAt"), "请选择结束时间");
            if (endAt.before(startAt)) throw new BizException("结束时间不能早于开始时间");
            startAt = Timestamp.valueOf(startAt.toLocalDateTime().toLocalDate().atStartOfDay());
            endAt = Timestamp.valueOf(endAt.toLocalDateTime().toLocalDate().atTime(23, 59, 59));
        }
        int allArea = SqlUtil.intOf(body.get("allArea"), 1) == 1 ? 1 : 0;
        String areaIds = allArea == 1 ? "" : checkAreas(body.get("areaIds"));
        int orderType = SqlUtil.intOf(body.get("orderType"), 1) == 1 ? 1 : 2;
        int checkOrder = SqlUtil.intOf(body.get("checkOrder"), 1) == 1 ? 1 : 0;
        int checkSettle = SqlUtil.intOf(body.get("checkSettle"), 0) == 1 ? 1 : 0;
        if (checkOrder == 0 && checkSettle == 0) throw new BizException("下单时校验与结账时校验至少开启一项");
        List<Map<String, Object>> dishes = checkDishes(body.get("dishes"));

        long id = idGen.next();
        jdbc.update("""
                INSERT INTO must_order_plan (id, tenant_id, store_id, plan_name, channels, time_type, start_at, end_at,
                    all_area, area_ids, order_type, rule_type, check_order, check_settle, status, created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, id, Ctx.tenantId(), storeId, name, channels, timeType, startAt, endAt,
                allArea, areaIds, orderType, 1, checkOrder, checkSettle, 1, Ctx.userId(), Ctx.userId());
        insertDishes(id, dishes);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        String name = checkName(body.get("planName"));
        assertNameUnique(name, SqlUtil.longOf(row.get("store_id")), id);
        String channels = checkChannels(body.get("channels"));
        int timeType = checkTimeType(body.get("timeType"));
        Timestamp startAt = null;
        Timestamp endAt = null;
        if (timeType == 2) {
            startAt = checkDateTime(body.get("startAt"), "请选择开始时间");
            endAt = checkDateTime(body.get("endAt"), "请选择结束时间");
            if (endAt.before(startAt)) throw new BizException("结束时间不能早于开始时间");
            startAt = Timestamp.valueOf(startAt.toLocalDateTime().toLocalDate().atStartOfDay());
            endAt = Timestamp.valueOf(endAt.toLocalDateTime().toLocalDate().atTime(23, 59, 59));
        }
        int allArea = SqlUtil.intOf(body.get("allArea"), 1) == 1 ? 1 : 0;
        String areaIds = allArea == 1 ? "" : checkAreas(body.get("areaIds"));
        int orderType = SqlUtil.intOf(body.get("orderType"), 1) == 1 ? 1 : 2;
        int checkOrder = SqlUtil.intOf(body.get("checkOrder"), 1) == 1 ? 1 : 0;
        int checkSettle = SqlUtil.intOf(body.get("checkSettle"), 0) == 1 ? 1 : 0;
        if (checkOrder == 0 && checkSettle == 0) throw new BizException("下单时校验与结账时校验至少开启一项");
        List<Map<String, Object>> dishes = checkDishes(body.get("dishes"));

        jdbc.update("""
                UPDATE must_order_plan SET plan_name = ?, channels = ?, time_type = ?, start_at = ?, end_at = ?,
                    all_area = ?, area_ids = ?, order_type = ?, check_order = ?, check_settle = ?,
                    updated_by = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """, name, channels, timeType, startAt, endAt, allArea, areaIds, orderType,
                checkOrder, checkSettle, Ctx.userId(), id, Ctx.tenantId());
        jdbc.update("DELETE FROM must_order_plan_dish WHERE tenant_id = ? AND plan_id = ?", Ctx.tenantId(), id);
        insertDishes(id, dishes);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> updateStatus(long id, Integer status) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确，仅支持启用/停用");
        jdbc.update("UPDATE must_order_plan SET status = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", status, Ctx.userId(), id, Ctx.tenantId());
        Map<String, Object> fresh = new LinkedHashMap<>(row);
        fresh.put("status", status);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", String.valueOf(id));
        out.put("status", status);
        out.put("bizStatus", bizStatusOf(fresh));
        return out;
    }

    @Transactional
    public void delete(long id) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        jdbc.update("UPDATE must_order_plan SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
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
            jdbc.update("UPDATE must_order_plan SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", deletable.size());
        out.put("failCount", 0);
        out.put("failures", new ArrayList<>());
        return out;
    }

    // ==================== 桌台区域 / 菜品选择 ====================

    public List<Map<String, Object>> tableAreas(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        StringBuilder sql = new StringBuilder("""
                SELECT a.id, a.area_name, a.store_id, s.store_name FROM biz_area a
                LEFT JOIN sys_store s ON s.id = a.store_id
                WHERE a.tenant_id = ? AND a.deleted_flag = 0 AND a.status = 1
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            sql.append(" AND a.store_id = ?");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            sql.append(" AND a.store_id = ?");
            args.add(storeFilter);
        }
        sql.append(" ORDER BY a.store_id, a.sort, a.id");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            String name = SqlUtil.str(r.get("area_name"));
            String storeName = SqlUtil.str(r.get("store_name"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("label", storeName.isEmpty() ? name : storeName + " - " + name);
            m.put("value", name);
            m.put("storeId", String.valueOf(SqlUtil.longOf(r.get("store_id"))));
            out.add(m);
        }
        return out;
    }

    /** 选择菜品弹窗：仅在售、未删除，按分类子树与条码/品名筛选 */
    public Map<String, Object> dishOptions(Map<String, Object> q) {
        long categoryId = SqlUtil.longOf(q.get("categoryId"));
        String keyword = SqlUtil.str(q.get("keyword"));
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        StringBuilder where = new StringBuilder(" WHERE d.tenant_id = ? AND d.deleted_flag = 0 AND d.status = 1");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (categoryId > 0) {
            Set<Long> ids = categoryWithChildren(categoryId);
            where.append(" AND d.category_id IN (").append(placeholders(ids.size())).append(")");
            args.addAll(ids);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND (d.dish_name LIKE ? OR d.dish_code LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM prod_dish d" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT d.* FROM prod_dish d" + where
                + " ORDER BY d.sort, d.id LIMIT ? OFFSET ?", pageArgs.toArray());
        Map<Long, String> specSummary = specSummaries(rows);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            long dishId = SqlUtil.longOf(r.get("id"));
            m.put("dishId", String.valueOf(dishId));
            m.put("dishCode", SqlUtil.str(r.get("dish_code")));
            m.put("dishName", r.get("dish_name"));
            m.put("unitName", SqlUtil.str(r.get("unit_name")));
            m.put("specSummary", specSummary.getOrDefault(dishId, ""));
            m.put("salePrice", r.get("sale_price"));
            m.put("memberPrice", r.get("member_price"));
            records.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        return out;
    }

    // ==================== 校验与工具 ====================

    private void insertDishes(long planId, List<Map<String, Object>> dishes) {
        int sort = 1;
        for (Map<String, Object> d : dishes) {
            jdbc.update("""
                    INSERT INTO must_order_plan_dish (id, tenant_id, plan_id, dish_id, dish_name, unit_name,
                        spec_summary, qty, sort_no)
                    VALUES (?,?,?,?,?,?,?,?,?)
                    """, idGen.next(), Ctx.tenantId(), planId, d.get("dishId"), d.get("dishName"),
                    d.get("unitName"), d.get("specSummary"), d.get("qty"), sort++);
        }
    }

    private List<Map<String, Object>> checkDishes(Object raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (!(raw instanceof List<?> list) || list.isEmpty()) throw new BizException("请添加必点菜品");
        Set<Long> seen = new LinkedHashSet<>();
        for (Object ro : list) {
            if (!(ro instanceof Map<?, ?> row)) continue;
            long dishId = SqlUtil.longOf(row.get("dishId"));
            if (dishId <= 0) throw new BizException("必点菜品不正确，请重新选择");
            if (!seen.add(dishId)) throw new BizException("必点菜品存在重复，请检查后重试");
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT * FROM prod_dish WHERE id = ? AND tenant_id = ? AND deleted_flag = 0",
                    dishId, Ctx.tenantId());
            if (rows.isEmpty()) throw new BizException("必点菜品不存在或已删除，请重新选择");
            Map<String, Object> dish = rows.get(0);
            BigDecimal qty = SqlUtil.dec(row.get("qty"), BigDecimal.ONE);
            if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) throw new BizException("必点数量必须大于 0");
            if (qty.stripTrailingZeros().scale() > 2) throw new BizException("必点数量最多保留两位小数");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("dishId", dishId);
            m.put("dishName", SqlUtil.str(dish.get("dish_name")));
            m.put("unitName", SqlUtil.str(dish.get("unit_name")));
            m.put("specSummary", firstSpecSummary(dishId));
            m.put("qty", qty.setScale(2, java.math.RoundingMode.HALF_UP));
            out.add(m);
        }
        if (out.isEmpty()) throw new BizException("请添加必点菜品");
        return out;
    }

    private String firstSpecSummary(long dishId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT spec_name FROM prod_dish_spec WHERE tenant_id = ? AND dish_id = ? ORDER BY sort, id",
                Ctx.tenantId(), dishId);
        List<String> names = new ArrayList<>();
        for (Map<String, Object> r : rows) names.add(SqlUtil.str(r.get("spec_name")));
        return names.isEmpty() ? "" : String.join("/", names);
    }

    private String checkName(Object raw) {
        String name = SqlUtil.str(raw);
        if (name.isEmpty()) throw new BizException("请填写方案名称");
        if (name.length() > MAX_NAME_LENGTH) throw new BizException("方案名称最多 " + MAX_NAME_LENGTH + " 个字");
        return name;
    }

    private String checkChannels(Object raw) {
        List<String> codes = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                String code = SqlUtil.str(o);
                if (code.isEmpty()) continue;
                if (!VALID_CODES.contains(code)) throw new BizException("活动渠道不正确：" + code);
                if (!codes.contains(code)) codes.add(code);
            }
        }
        if (codes.isEmpty()) throw new BizException("请至少选择一个活动渠道");
        return String.join(",", codes);
    }

    private int checkTimeType(Object raw) {
        int type = SqlUtil.intOf(raw, 1);
        if (type != 1 && type != 2) throw new BizException("活动时间类型不正确");
        return type;
    }

    private Timestamp checkDateTime(Object raw, String message) {
        String value = SqlUtil.str(raw);
        if (value.isEmpty()) throw new BizException(message);
        try {
            String normalized = value.replace('T', ' ');
            if (normalized.length() == 10) normalized = normalized + " 00:00:00";
            if (normalized.length() == 16) normalized = normalized + ":00";
            return Timestamp.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            throw new BizException(message);
        }
    }

    private String checkAreas(Object raw) {
        List<String> ids = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                long id = SqlUtil.longOf(o);
                if (id > 0 && !ids.contains(String.valueOf(id))) ids.add(String.valueOf(id));
            }
        }
        if (ids.isEmpty()) throw new BizException("请选择桌台区域");
        for (String id : ids) {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT id FROM biz_area WHERE id = ? AND tenant_id = ? AND deleted_flag = 0",
                    Long.valueOf(id), Ctx.tenantId());
            if (rows.isEmpty()) throw new BizException("桌台区域不存在，请重新选择");
        }
        return String.join(",", ids);
    }

    private void assertNameUnique(String name, long storeId, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM must_order_plan WHERE tenant_id = ? AND store_id = ? AND plan_name = ? "
                + "AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name, excludeId);
        if (count != null && count > 0) throw new BizException("方案名称已存在");
    }

    private int bizStatusOf(Map<String, Object> plan) {
        if (SqlUtil.intOf(plan.get("status"), 1) == 0) return 3;
        if (SqlUtil.intOf(plan.get("time_type"), 1) == 1) return 2;
        LocalDateTime now = LocalDateTime.now();
        Timestamp start = (Timestamp) plan.get("start_at");
        Timestamp end = (Timestamp) plan.get("end_at");
        if (start != null && now.isBefore(start.toLocalDateTime())) return 1;
        if (end != null && now.isAfter(end.toLocalDateTime())) return 4;
        return 2;
    }

    private Set<Long> categoryWithChildren(long categoryId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, parent_id FROM prod_category WHERE tenant_id = ? AND deleted_flag = 0
                """, Ctx.tenantId());
        Map<Long, List<Long>> children = new HashMap<>();
        for (Map<String, Object> r : rows) {
            children.computeIfAbsent(SqlUtil.longOf(r.get("parent_id")), k -> new ArrayList<>())
                    .add(SqlUtil.longOf(r.get("id")));
        }
        Set<Long> out = new LinkedHashSet<>();
        collect(categoryId, children, out);
        return out;
    }

    private void collect(long id, Map<Long, List<Long>> children, Set<Long> out) {
        if (!out.add(id)) return;
        for (Long child : children.getOrDefault(id, List.of())) collect(child, children, out);
    }

    private Map<Long, String> specSummaries(List<Map<String, Object>> rows) {
        Map<Long, String> out = new HashMap<>();
        if (rows.isEmpty()) return out;
        List<Object> ids = new ArrayList<>();
        for (Map<String, Object> r : rows) ids.add(SqlUtil.longOf(r.get("id")));
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.addAll(ids);
        for (Map<String, Object> r : jdbc.queryForList("SELECT dish_id, spec_name FROM prod_dish_spec "
                + "WHERE tenant_id = ? AND dish_id IN (" + placeholders(ids.size()) + ") ORDER BY sort, id",
                args.toArray())) {
            out.merge(SqlUtil.longOf(r.get("dish_id")), SqlUtil.str(r.get("spec_name")), (a, b) -> a + "/" + b);
        }
        return out;
    }

    private List<String> splitIds(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String part : raw.split(",")) {
            String v = part.trim();
            if (!v.isEmpty()) out.add(v);
        }
        return out;
    }

    private static LocalDate dateOf(Object raw, LocalDate fallback) {
        String value = SqlUtil.str(raw);
        if (value.isEmpty()) return fallback;
        try {
            return LocalDate.parse(value.substring(0, 10));
        } catch (Exception e) {
            return fallback;
        }
    }

    private String storeName(long storeId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT store_name FROM sys_store WHERE id = ? AND tenant_id = ?", storeId, Ctx.tenantId());
        return rows.isEmpty() ? "门店" : SqlUtil.str(rows.get(0).get("store_name"));
    }

    private Map<String, Object> load(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM must_order_plan WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("必点方案不存在或已删除");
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
            throw new BizException("总部下发的必点方案门店仅可查看");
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

    private static String placeholders(int n) {
        return String.join(",", java.util.Collections.nCopies(n, "?"));
    }
}

package com.chainpos.combo;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import com.chainpos.dish.PinyinUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 套餐设置：套餐档案 + 套餐分组 + 组内菜品明细。
 * 门店归属：store_id=0 为总部下发（门店只读），store_id>0 为门店自建。
 * 状态：status 仅存手动启停（1 启用 / 2 停用），列表 saleStatus 由售卖星期与时段实时计算。
 */
@Service
public class ComboService {
    private static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;
    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "webp");
    private static final ObjectMapper JSON = new ObjectMapper();

    static final Map<String, String> CHANNELS = new LinkedHashMap<>();
    static {
        CHANNELS.put("offline", "线下门店");
        CHANNELS.put("online", "外卖平台");
        CHANNELS.put("mini", "小程序");
    }

    static final Map<String, String> DISPLAY_CHANNELS = new LinkedHashMap<>();
    static {
        DISPLAY_CHANNELS.put("pos", "收银POS");
        DISPLAY_CHANNELS.put("scan", "扫码点餐");
        DISPLAY_CHANNELS.put("pad", "平板端");
        DISPLAY_CHANNELS.put("staff", "员工端");
    }

    static final Map<String, String> COMMISSION_TYPES = new LinkedHashMap<>();
    static {
        COMMISSION_TYPES.put("0", "无");
        COMMISSION_TYPES.put("1", "按固定金额");
        COMMISSION_TYPES.put("2", "按比例");
    }

    static final Map<String, String> COMBO_TYPES = new LinkedHashMap<>();
    static {
        COMBO_TYPES.put("1", "固定套餐");
        COMBO_TYPES.put("2", "手动套餐");
    }

    /** 套餐属性：JSON 键 -> 数据库列 */
    static final Map<String, String> ATTRS = new LinkedHashMap<>();
    static {
        ATTRS.put("discountable", "attr_discount");
        ATTRS.put("minConsume", "attr_min_consume");
        ATTRS.put("point", "attr_point");
        ATTRS.put("giftable", "attr_gift");
        ATTRS.put("recommend", "attr_recommend");
        ATTRS.put("giftBalance", "attr_gift_balance");
    }

    private final JdbcTemplate jdbc;
    private final IdGen idGen;
    private final Path uploadRoot;

    public ComboService(JdbcTemplate jdbc, IdGen idGen,
                        @Value("${app.upload-dir:./data/uploads}") String uploadDir) {
        this.jdbc = jdbc;
        this.idGen = idGen;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    // ==================== 列表 ====================

    public Map<String, Object> list(Map<String, Object> q) {
        boolean scoped = storeScoped();
        long scopeStore = scoped ? requireStore() : 0L;
        long storeFilter = scoped ? scopeStore : SqlUtil.longOf(q.get("storeId"));
        long categoryId = SqlUtil.longOf(q.get("categoryId"));
        int comboType = SqlUtil.intOf(q.get("comboType"), 0);
        String keyword = SqlUtil.str(q.get("keyword"));
        String statusParam = SqlUtil.str(q.get("saleStatus"));
        Integer saleStatusFilter = statusParam.isEmpty() ? null : Integer.valueOf(statusParam);
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        StringBuilder where = new StringBuilder(" WHERE c.tenant_id = ? AND c.deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeFilter > 0) {
            where.append(" AND (c.store_id = 0 OR c.store_id = ?)");
            args.add(storeFilter);
        }
        if (categoryId > 0) {
            Set<Long> ids = categoryWithChildren(categoryId);
            where.append(" AND c.category_id IN (").append(placeholders(ids.size())).append(")");
            args.addAll(ids);
        }
        if (comboType > 0) {
            where.append(" AND c.combo_type = ?");
            args.add(comboType);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND (c.combo_name LIKE ? OR c.pinyin_code LIKE ? OR c.pos_code LIKE ?)");
            String like = "%" + keyword + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }

        String sql = """
                SELECT c.*, cat.category_name, st.store_name
                FROM prod_combo c
                LEFT JOIN prod_category cat ON cat.id = c.category_id AND cat.tenant_id = c.tenant_id
                LEFT JOIN sys_store st ON st.id = c.store_id
                """ + where + " ORDER BY c.sort, c.id";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args.toArray());

        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = rowOf(r);
            if (saleStatusFilter != null && SqlUtil.intOf(m.get("saleStatus"), 1) != saleStatusFilter) continue;
            records.add(m);
        }
        sort(records, SqlUtil.str(q.get("sortField")), SqlUtil.str(q.get("sortOrder")).toLowerCase());

        int from = Math.min((page - 1) * size, records.size());
        int to = Math.min(from + size, records.size());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", new ArrayList<>(records.subList(from, to)));
        out.put("total", records.size());
        out.put("page", page);
        out.put("size", size);
        return out;
    }

    private void sort(List<Map<String, Object>> records, String field, String order) {
        Comparator<Map<String, Object>> cmp = switch (field) {
            case "comboName" -> Comparator.<Map<String, Object>, String>comparing(m -> SqlUtil.str(m.get("comboName")));
            case "categoryName" -> Comparator.<Map<String, Object>, String>comparing(m -> SqlUtil.str(m.get("categoryName")));
            case "price" -> Comparator.<Map<String, Object>, BigDecimal>comparing(
                    m -> SqlUtil.dec(m.get("price"), BigDecimal.ZERO));
            case "memberPrice1" -> Comparator.<Map<String, Object>, BigDecimal>comparing(
                    m -> SqlUtil.dec(m.get("memberPrice1"), BigDecimal.ZERO));
            case "unit" -> Comparator.<Map<String, Object>, String>comparing(m -> SqlUtil.str(m.get("unit")));
            case "comboType" -> Comparator.<Map<String, Object>, Integer>comparing(m -> SqlUtil.intOf(m.get("comboType"), 2));
            case "channel" -> Comparator.<Map<String, Object>, String>comparing(m -> SqlUtil.str(m.get("channel")));
            case "discountable" -> Comparator.<Map<String, Object>, Boolean>comparing(
                    m -> Boolean.TRUE.equals(m.get("discountable")));
            case "posCode" -> Comparator.<Map<String, Object>, String>comparing(m -> SqlUtil.str(m.get("posCode")));
            case "saleStatus" -> Comparator.<Map<String, Object>, Integer>comparing(
                    m -> SqlUtil.intOf(m.get("saleStatus"), 1));
            default -> null;
        };
        if (cmp == null || (!"asc".equals(order) && !"desc".equals(order))) return;
        records.sort("desc".equals(order) ? cmp.reversed() : cmp);
    }

    private Map<String, Object> rowOf(Map<String, Object> r) {
        long storeId = SqlUtil.longOf(r.get("store_id"));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", SqlUtil.longOf(r.get("id")));
        m.put("storeId", storeId);
        m.put("storeName", storeId <= 0 ? "全部门店" : SqlUtil.str(r.get("store_name")));
        m.put("comboName", r.get("combo_name"));
        m.put("categoryId", SqlUtil.longOf(r.get("category_id")));
        m.put("categoryName", SqlUtil.str(r.get("category_name")));
        m.put("comboType", SqlUtil.intOf(r.get("combo_type"), 2));
        m.put("comboTypeName", COMBO_TYPES.getOrDefault(String.valueOf(SqlUtil.intOf(r.get("combo_type"), 2)), "手动套餐"));
        m.put("price", r.get("price"));
        m.put("memberPrice1", r.get("member_price1"));
        m.put("memberPrice2", r.get("member_price2"));
        m.put("memberPrice3", r.get("member_price3"));
        m.put("unit", r.get("unit"));
        m.put("channel", SqlUtil.str(r.get("channel")));
        m.put("channelName", CHANNELS.getOrDefault(SqlUtil.str(r.get("channel")), "线下门店"));
        m.put("posCode", SqlUtil.str(r.get("pos_code")));
        m.put("pinyinCode", SqlUtil.str(r.get("pinyin_code")));
        m.put("costPrice", r.get("cost_price"));
        m.put("orderLimit", SqlUtil.intOf(r.get("order_limit"), 0));
        m.put("status", SqlUtil.intOf(r.get("status"), 1));
        m.put("saleStatus", saleStatusOf(r));
        m.put("hqLocked", SqlUtil.intOf(r.get("hq_locked"), 0) == 1);
        m.put("imageUrl", SqlUtil.str(r.get("image_url")));
        for (Map.Entry<String, String> e : ATTRS.entrySet()) {
            m.put(e.getKey(), SqlUtil.intOf(r.get(e.getValue()), 1) == 1);
        }
        boolean scoped = storeScoped();
        m.put("readOnly", scoped && (storeId == 0 || SqlUtil.intOf(r.get("hq_locked"), 0) == 1));
        return m;
    }

    /** 售卖状态：0 未开始 / 1 进行中 / 2 已停用 */
    private int saleStatusOf(Map<String, Object> r) {
        int manual = SqlUtil.intOf(r.get("status"), 1);
        if (manual == 2) return 2;
        LocalDateTime now = LocalDateTime.now();
        Object start = r.get("start_time");
        if (start instanceof Timestamp ts && now.isBefore(ts.toLocalDateTime())) return 0;
        Object end = r.get("end_time");
        if (end instanceof Timestamp ts && now.isAfter(ts.toLocalDateTime())) return 2;
        String weekdays = SqlUtil.str(r.get("sale_weekdays"));
        if (weekdays.length() == 7) {
            int idx = now.getDayOfWeek().getValue() - 1;
            if (weekdays.charAt(idx) != '1') return 0;
        }
        List<int[]> slots = parseSlotRanges(SqlUtil.str(r.get("sale_time_slots")));
        if (slots.isEmpty()) return 2;
        int minute = now.getHour() * 60 + now.getMinute();
        for (int[] s : slots) {
            if (minute >= s[0] && minute <= s[1]) return 1;
        }
        for (int[] s : slots) {
            if (minute < s[0]) return 0;
        }
        return 2;
    }

    private List<int[]> parseSlotRanges(String raw) {
        List<int[]> out = new ArrayList<>();
        for (Map<String, String> slot : parseSlots(raw)) {
            int[] range = slotRange(slot.get("start"), slot.get("end"));
            if (range != null) out.add(range);
        }
        out.sort(Comparator.comparingInt(a -> a[0]));
        return out;
    }

    private List<Map<String, String>> parseSlots(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) return new ArrayList<>();
        try {
            List<Map<String, String>> list = JSON.readValue(text, new TypeReference<>() {});
            List<Map<String, String>> out = new ArrayList<>();
            for (Map<String, String> item : list) {
                if (item == null) continue;
                Map<String, String> m = new LinkedHashMap<>();
                m.put("start", SqlUtil.str(item.get("start")));
                m.put("end", SqlUtil.str(item.get("end")));
                out.add(m);
            }
            return out;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private int[] slotRange(String start, String end) {
        LocalTime s = parseTime(start);
        LocalTime e = parseTime(end);
        if (s == null || e == null) return null;
        return new int[]{s.getHour() * 60 + s.getMinute(), e.getHour() * 60 + e.getMinute()};
    }

    private LocalTime parseTime(String text) {
        String v = text == null ? "" : text.trim();
        if (!v.matches("\\d{1,2}:\\d{2}")) return null;
        int h = Integer.parseInt(v.substring(0, v.indexOf(':')));
        int m = Integer.parseInt(v.substring(v.indexOf(':') + 1));
        if (h > 23 || m > 59) return null;
        return LocalTime.of(h, m);
    }

    // ==================== 详情 ====================

    public Map<String, Object> detail(long id) {
        Map<String, Object> row = load(id);
        assertVisible(row);
        Map<String, Object> m = rowOf(row);
        m.put("saleWeekdays", SqlUtil.str(row.get("sale_weekdays")));
        m.put("weekdays", weekdaysOf(SqlUtil.str(row.get("sale_weekdays"))));
        m.put("timeSlots", parseSlots(SqlUtil.str(row.get("sale_time_slots"))));
        m.put("displayChannels", channelsOf(SqlUtil.str(row.get("display_channels"))));
        m.put("commissionType", SqlUtil.intOf(row.get("commission_type"), 0));
        m.put("commissionValue", row.get("commission_value"));
        m.put("bannerUrl", SqlUtil.str(row.get("banner_url")));
        m.put("startTime", row.get("start_time"));
        m.put("endTime", row.get("end_time"));
        m.put("remark", SqlUtil.str(row.get("remark")));
        m.put("storeLimited", storeScoped() && SqlUtil.longOf(row.get("store_id")) == 0);
        m.put("groups", groups(id));
        return m;
    }

    private List<Integer> weekdaysOf(String code) {
        List<Integer> out = new ArrayList<>();
        String v = code == null ? "" : code;
        for (int i = 0; i < 7; i++) {
            if (v.length() > i && v.charAt(i) == '1') out.add(i + 1);
        }
        return out;
    }

    private List<String> channelsOf(String code) {
        List<String> out = new ArrayList<>();
        String v = code == null ? "" : code;
        for (String part : v.split(",")) {
            String p = part.trim();
            if (DISPLAY_CHANNELS.containsKey(p)) out.add(p);
        }
        return out;
    }

    private List<Map<String, Object>> groups(long comboId) {
        List<Map<String, Object>> groupRows = jdbc.queryForList("""
                SELECT * FROM combo_group WHERE tenant_id = ? AND combo_id = ? ORDER BY sort, id
                """, Ctx.tenantId(), comboId);
        List<Map<String, Object>> items = jdbc.queryForList("""
                SELECT ci.*, d.dish_code, d.dish_name, d.status AS dish_status, d.deleted_flag AS dish_deleted,
                       cat.category_name
                FROM combo_item ci
                LEFT JOIN prod_dish d ON d.id = ci.dish_id AND d.tenant_id = ci.tenant_id
                LEFT JOIN prod_category cat ON cat.id = d.category_id AND cat.tenant_id = d.tenant_id
                WHERE ci.tenant_id = ? AND ci.combo_id = ?
                ORDER BY ci.sort, ci.id
                """, Ctx.tenantId(), comboId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> g : groupRows) {
            long gid = SqlUtil.longOf(g.get("id"));
            Map<String, Object> gm = new LinkedHashMap<>();
            gm.put("id", gid);
            gm.put("groupName", g.get("group_name"));
            gm.put("selectCount", SqlUtil.intOf(g.get("select_count"), 1));
            gm.put("repeatAllowed", SqlUtil.intOf(g.get("repeat_allowed"), 0) == 1);
            gm.put("selectMode", SqlUtil.str(g.get("select_mode")));
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Map<String, Object> it : items) {
                if (SqlUtil.longOf(it.get("group_id")) != gid) continue;
                rows.add(itemOf(it));
            }
            gm.put("items", rows);
            out.add(gm);
        }
        return out;
    }

    private Map<String, Object> itemOf(Map<String, Object> it) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", SqlUtil.longOf(it.get("id")));
        m.put("dishId", SqlUtil.longOf(it.get("dish_id")));
        m.put("dishCode", SqlUtil.str(it.get("dish_code")));
        m.put("dishName", SqlUtil.str(it.get("dish_name")));
        m.put("categoryName", SqlUtil.str(it.get("category_name")));
        m.put("specId", SqlUtil.longOf(it.get("spec_id")));
        m.put("specName", SqlUtil.str(it.get("spec_name")));
        m.put("quantity", it.get("quantity"));
        m.put("unit", SqlUtil.str(it.get("unit")));
        m.put("price", it.get("price"));
        m.put("addPrice", it.get("add_price"));
        m.put("reducePrice", it.get("reduce_price"));
        m.put("required", SqlUtil.intOf(it.get("is_required"), 0) == 1);
        boolean invalid = SqlUtil.longOf(it.get("dish_id")) <= 0 || it.get("dish_name") == null
                || SqlUtil.intOf(it.get("dish_status"), 1) != 1
                || SqlUtil.intOf(it.get("dish_deleted"), 0) == 1;
        m.put("invalid", invalid);
        return m;
    }

    // ==================== 新增 / 修改 ====================

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        boolean scoped = storeScoped();
        long storeId = scoped ? requireStore() : SqlUtil.longOf(body.get("storeId"));
        if (storeId > 0) assertStore(storeId);
        int comboType = SqlUtil.intOf(body.get("comboType"), 2);
        checkComboType(comboType);
        String name = checkName(body.get("comboName"));
        assertNameUnique(name, storeId, null);
        String posCode = checkPosCode(body.get("posCode"), null);
        long categoryId = SqlUtil.longOf(body.get("categoryId"));
        if (categoryId <= 0) throw new BizException("请选择菜品分类");

        Map<String, Object> form = normalize(body, comboType);
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO prod_combo (id, tenant_id, store_id, combo_name, category_id, combo_type, price,
                    member_price1, member_price2, member_price3, unit, channel, pos_code, pinyin_code,
                    commission_type, commission_value, cost_price, order_limit, sale_weekdays, sale_time_slots,
                    display_channels, image_url, banner_url, attr_discount, attr_min_consume, attr_point, attr_gift,
                    attr_recommend, attr_gift_balance, status, hq_locked, start_time, end_time, sort, remark,
                    created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """,
                id, Ctx.tenantId(), storeId, name, categoryId, comboType, form.get("price"),
                form.get("memberPrice1"), form.get("memberPrice2"), form.get("memberPrice3"),
                form.get("unit"), form.get("channel"), posCode, form.get("pinyinCode"),
                form.get("commissionType"), form.get("commissionValue"), form.get("costPrice"),
                form.get("orderLimit"), form.get("saleWeekdays"), form.get("timeSlots"),
                form.get("displayChannels"), form.get("imageUrl"), form.get("bannerUrl"),
                form.get("discountable"), form.get("minConsume"), form.get("point"), form.get("giftable"),
                form.get("recommend"), form.get("giftBalance"), form.get("status"),
                storeId == 0 ? 1 : 0, form.get("startTime"), form.get("endTime"),
                SqlUtil.intOf(body.get("sortNo"), 0), SqlUtil.str(body.get("remark")),
                Ctx.userId(), Ctx.userId());
        saveGroups(id, comboType, body.get("groups"));
        return detail(id);
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = load(id);
        assertWritable(row);
        int comboType = SqlUtil.intOf(body.get("comboType"), SqlUtil.intOf(row.get("combo_type"), 2));
        checkComboType(comboType);
        if (comboType != SqlUtil.intOf(row.get("combo_type"), 2)) {
            throw new BizException("套餐类型保存后不可切换");
        }
        long storeId = SqlUtil.longOf(row.get("store_id"));
        String name = checkName(body.get("comboName"));
        assertNameUnique(name, storeId, id);
        String posCode = checkPosCode(body.get("posCode"), id);
        long categoryId = SqlUtil.longOf(body.get("categoryId"));
        if (categoryId <= 0) throw new BizException("请选择菜品分类");

        Map<String, Object> form = normalize(body, comboType);
        jdbc.update("""
                UPDATE prod_combo SET combo_name = ?, category_id = ?, combo_type = ?, price = ?,
                    member_price1 = ?, member_price2 = ?, member_price3 = ?, unit = ?, channel = ?, pos_code = ?,
                    pinyin_code = ?, commission_type = ?, commission_value = ?, cost_price = ?, order_limit = ?,
                    sale_weekdays = ?, sale_time_slots = ?, display_channels = ?, image_url = ?, banner_url = ?,
                    attr_discount = ?, attr_min_consume = ?, attr_point = ?, attr_gift = ?, attr_recommend = ?,
                    attr_gift_balance = ?, status = ?, start_time = ?, end_time = ?, sort = ?, remark = ?,
                    updated_by = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """,
                name, categoryId, comboType, form.get("price"), form.get("memberPrice1"), form.get("memberPrice2"),
                form.get("memberPrice3"), form.get("unit"), form.get("channel"), posCode, form.get("pinyinCode"),
                form.get("commissionType"), form.get("commissionValue"), form.get("costPrice"),
                form.get("orderLimit"), form.get("saleWeekdays"), form.get("timeSlots"), form.get("displayChannels"),
                form.get("imageUrl"), form.get("bannerUrl"), form.get("discountable"), form.get("minConsume"),
                form.get("point"), form.get("giftable"), form.get("recommend"), form.get("giftBalance"),
                form.get("status"), form.get("startTime"), form.get("endTime"),
                SqlUtil.intOf(body.get("sortNo"), SqlUtil.intOf(row.get("sort"), 0)),
                SqlUtil.str(body.get("remark")), Ctx.userId(), id, Ctx.tenantId());
        jdbc.update("DELETE FROM combo_group WHERE tenant_id = ? AND combo_id = ?", Ctx.tenantId(), id);
        jdbc.update("DELETE FROM combo_item WHERE tenant_id = ? AND combo_id = ?", Ctx.tenantId(), id);
        saveGroups(id, comboType, body.get("groups"));
        return detail(id);
    }

    @Transactional
    public Map<String, Object> updateStatus(long id, Integer status) {
        Map<String, Object> row = load(id);
        assertWritable(row);
        if (status == null || (status != 1 && status != 2)) throw new BizException("状态值不正确，仅支持启用/停用");
        jdbc.update("UPDATE prod_combo SET status = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", status, Ctx.userId(), id, Ctx.tenantId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("status", status);
        return out;
    }

    @Transactional
    public void delete(long id) {
        Map<String, Object> row = load(id);
        assertWritable(row);
        long refs = countOrders(id);
        if (refs > 0) throw new BizException("该套餐已被 " + refs + " 条订单引用，请改为停用");
        jdbc.update("UPDATE prod_combo SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
        jdbc.update("DELETE FROM combo_group WHERE tenant_id = ? AND combo_id = ?", Ctx.tenantId(), id);
        jdbc.update("DELETE FROM combo_item WHERE tenant_id = ? AND combo_id = ?", Ctx.tenantId(), id);
    }

    @Transactional
    public Map<String, Object> batchDelete(List<Object> ids) {
        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            try {
                delete(id);
                success++;
            } catch (BizException e) {
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("id", String.valueOf(id));
                f.put("comboName", comboName(id));
                f.put("reason", e.getMessage());
                failures.add(f);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", success);
        out.put("failCount", failures.size());
        out.put("failures", failures);
        return out;
    }

    // ==================== 下拉与选菜 ====================

    public Map<String, Object> options() {
        boolean scoped = storeScoped();
        long scopeStore = scoped ? requireStore() : 0L;
        List<Map<String, Object>> stores = new ArrayList<>();
        if (!scoped) {
            for (Map<String, Object> s : jdbc.queryForList("""
                    SELECT id, store_name FROM sys_store WHERE tenant_id = ? AND deleted_flag = 0 ORDER BY id
                    """, Ctx.tenantId())) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("value", String.valueOf(SqlUtil.longOf(s.get("id"))));
                m.put("label", s.get("store_name"));
                stores.add(m);
            }
        }
        List<Map<String, Object>> units = new ArrayList<>();
        StringBuilder unitSql = new StringBuilder("""
                SELECT unit_name FROM prod_unit WHERE tenant_id = ? AND deleted_flag = 0 AND status = 1
                """);
        List<Object> unitArgs = new ArrayList<>();
        unitArgs.add(Ctx.tenantId());
        if (scoped) {
            unitSql.append(" AND store_id IN (0, ?)");
            unitArgs.add(scopeStore);
        }
        unitSql.append(" ORDER BY sort_no, id");
        for (Map<String, Object> u : jdbc.queryForList(unitSql.toString(), unitArgs.toArray())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("value", SqlUtil.str(u.get("unit_name")));
            m.put("label", SqlUtil.str(u.get("unit_name")));
            units.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("stores", stores);
        out.put("scopeStoreId", scopeStore);
        out.put("categories", categoryTree());
        out.put("units", units);
        out.put("channels", optionList(CHANNELS));
        out.put("displayChannels", optionList(DISPLAY_CHANNELS));
        out.put("commissionTypes", optionList(COMMISSION_TYPES));
        out.put("comboTypes", optionList(COMBO_TYPES));
        return out;
    }

    private List<Map<String, Object>> optionList(Map<String, String> source) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<String, String> e : source.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("value", e.getKey());
            m.put("label", e.getValue());
            out.add(m);
        }
        return out;
    }

    private List<Map<String, Object>> categoryTree() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, parent_id, category_name FROM prod_category
                WHERE tenant_id = ? AND deleted_flag = 0 AND status = 1 ORDER BY sort, id
                """, Ctx.tenantId());
        Map<Long, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", SqlUtil.longOf(r.get("id")));
            node.put("parentId", SqlUtil.longOf(r.get("parent_id")));
            node.put("categoryName", r.get("category_name"));
            node.put("children", new ArrayList<Map<String, Object>>());
            nodes.put(SqlUtil.longOf(r.get("id")), node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : nodes.values()) {
            long pid = SqlUtil.longOf(node.get("parentId"));
            Map<String, Object> parent = nodes.get(pid);
            if (parent != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> pc = (List<Map<String, Object>>) parent.get("children");
                pc.add(node);
            } else {
                roots.add(node);
            }
        }
        prune(roots);
        return roots;
    }

    @SuppressWarnings("unchecked")
    private void prune(List<Map<String, Object>> nodes) {
        for (Map<String, Object> node : nodes) {
            List<Map<String, Object>> children = (List<Map<String, Object>>) node.get("children");
            if (children == null || children.isEmpty()) {
                node.remove("children");
            } else {
                prune(children);
            }
        }
    }

    public Map<String, Object> dishSearch(Map<String, Object> q) {
        long categoryId = SqlUtil.longOf(q.get("categoryId"));
        String keyword = SqlUtil.str(q.get("keyword"));
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 20);
        if (size < 1) size = 20;
        if (size > 100) size = 100;
        StringBuilder where = new StringBuilder(" WHERE d.tenant_id = ? AND d.deleted_flag = 0 AND d.status = 1");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (categoryId > 0) {
            Set<Long> ids = categoryWithChildren(categoryId);
            where.append(" AND d.category_id IN (").append(placeholders(ids.size())).append(")");
            args.addAll(ids);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND (d.dish_name LIKE ? OR d.dish_code LIKE ? OR d.pinyin_code LIKE ?)");
            String like = "%" + keyword + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM prod_dish d" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT d.id, d.dish_code, d.dish_name, d.unit_name, d.sale_price, d.cost_price, d.category_id,
                       c.category_name
                FROM prod_dish d
                LEFT JOIN prod_category c ON c.id = d.category_id AND c.tenant_id = d.tenant_id
                """ + where + " ORDER BY d.sort, d.id LIMIT ? OFFSET ?", pageArgs.toArray());
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            long dishId = SqlUtil.longOf(r.get("id"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", dishId);
            m.put("dishCode", r.get("dish_code"));
            m.put("dishName", r.get("dish_name"));
            m.put("categoryName", SqlUtil.str(r.get("category_name")));
            m.put("unitName", SqlUtil.str(r.get("unit_name")));
            m.put("price", r.get("sale_price"));
            m.put("costPrice", r.get("cost_price"));
            m.put("specs", specList(dishId));
            records.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        return out;
    }

    private List<Map<String, Object>> specList(long dishId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT id, spec_name, price FROM prod_dish_spec
                WHERE tenant_id = ? AND dish_id = ? AND status = 1 ORDER BY sort, id
                """, Ctx.tenantId(), dishId)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(r.get("id")));
            m.put("specName", r.get("spec_name"));
            m.put("price", r.get("price"));
            out.add(m);
        }
        return out;
    }

    // ==================== 图片 ====================

    public Map<String, Object> uploadImage(MultipartFile file, String type) {
        if (file == null || file.isEmpty()) throw new BizException("请先选择图片");
        String ext = extOf(file.getOriginalFilename());
        if (!IMAGE_EXT.contains(ext)) throw new BizException("仅支持 jpg/png/webp 图片");
        if (file.getSize() > MAX_IMAGE_SIZE) throw new BizException("单张图片不能超过 2MB");
        String name = "combo-" + idGen.next() + "." + ext;
        try {
            Path dir = uploadRoot.resolve("combo");
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(name));
        } catch (Exception e) {
            throw new BizException("图片保存失败，请稍后重试");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("url", "/api/files/combo/" + name);
        out.put("type", type == null || type.isBlank() ? "image" : type);
        return out;
    }

    // ==================== 校验与写入 ====================

    private Map<String, Object> normalize(Map<String, Object> body, int comboType) {
        BigDecimal price = SqlUtil.dec(body.get("price"), null);
        BigDecimal member1 = money(body.get("memberPrice1"));
        BigDecimal member2 = money(body.get("memberPrice2"));
        BigDecimal member3 = money(body.get("memberPrice3"));
        BigDecimal cost = SqlUtil.dec(body.get("costPrice"), null);
        if (price == null || price.compareTo(BigDecimal.ZERO) == 0) {
            if (comboType != 1) throw new BizException("请填写套餐价格");
            price = itemPriceSum(body.get("groups"));
        }
        if (price != null && price.compareTo(BigDecimal.ZERO) < 0) throw new BizException("套餐价格不能为负数");
        if (member1.compareTo(BigDecimal.ZERO) < 0 || member2.compareTo(BigDecimal.ZERO) < 0
                || member3.compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException("会员价不能为负数");
        }
        if (cost != null && cost.compareTo(BigDecimal.ZERO) < 0) throw new BizException("成本价不能为负数");

        String unit = SqlUtil.str(body.get("unit"));
        if (unit.isEmpty()) throw new BizException("请选择套餐单位");
        String channel = SqlUtil.str(body.get("channel"));
        if (!CHANNELS.containsKey(channel)) throw new BizException("请选择所属渠道");
        int commissionType = SqlUtil.intOf(body.get("commissionType"), 0);
        if (commissionType < 0 || commissionType > 2) throw new BizException("提成方式不正确");
        BigDecimal commissionValue = money(body.get("commissionValue"));
        if (commissionType == 2 && commissionValue.compareTo(new BigDecimal("100")) > 0) {
            throw new BizException("比例提成不能超过 100%");
        }
        int orderLimit = SqlUtil.intOf(body.get("orderLimit"), 0);
        if (orderLimit < 0) throw new BizException("每单限点必须为正整数");

        String weekdays = weekdaysCode(body.get("weekdays"), body.get("saleWeekdays"));
        if (weekdays.chars().filter(ch -> ch == '1').count() == 0) throw new BizException("请至少选择一个售卖星期");
        String slots = slotsJson(body.get("timeSlots"));
        if (slots == null) throw new BizException("请至少设置一个售卖时段");
        String display = displayCode(body.get("displayChannels"));
        if (display.isEmpty()) throw new BizException("显示端至少勾选一个");

        BigDecimal costSum = itemCostSum(body.get("groups"));
        int status = SqlUtil.intOf(body.get("status"), 1);
        if (status != 1 && status != 2) status = 1;

        Map<String, Object> form = new LinkedHashMap<>();
        form.put("price", price == null ? BigDecimal.ZERO : price.setScale(2, RoundingMode.HALF_UP));
        form.put("memberPrice1", member1);
        form.put("memberPrice2", member2);
        form.put("memberPrice3", member3);
        form.put("costPrice", (cost == null ? costSum : cost).setScale(2, RoundingMode.HALF_UP));
        form.put("unit", unit);
        form.put("channel", channel);
        form.put("pinyinCode", pinyin(body.get("pinyinCode"), SqlUtil.str(body.get("comboName"))));
        form.put("commissionType", commissionType);
        form.put("commissionValue", commissionValue);
        form.put("orderLimit", orderLimit);
        form.put("saleWeekdays", weekdays);
        form.put("timeSlots", slots);
        form.put("displayChannels", display);
        form.put("imageUrl", SqlUtil.str(body.get("imageUrl")));
        form.put("bannerUrl", SqlUtil.str(body.get("bannerUrl")));
        for (Map.Entry<String, String> e : ATTRS.entrySet()) {
            form.put(e.getKey(), boolOf(body.get(e.getKey()), !"recommend".equals(e.getKey())));
        }
        form.put("status", status);
        form.put("startTime", timestamp(body.get("startTime")));
        form.put("endTime", timestamp(body.get("endTime")));
        return form;
    }

    private String pinyin(Object given, String name) {
        String v = SqlUtil.str(given).trim();
        if (!v.isEmpty()) return v.length() > 64 ? v.substring(0, 64) : v;
        return PinyinUtil.initials(name);
    }

    private String weekdaysCode(Object list, Object raw) {
        if (list instanceof List<?> days) {
            boolean[] picked = new boolean[7];
            for (Object d : days) {
                int idx = SqlUtil.intOf(d, 0) - 1;
                if (idx >= 0 && idx < 7) picked[idx] = true;
            }
            StringBuilder sb = new StringBuilder();
            for (boolean b : picked) sb.append(b ? '1' : '0');
            return sb.toString();
        }
        String text = SqlUtil.str(raw);
        if (text.matches("[01]{7}")) return text;
        return "1111111";
    }

    private String slotsJson(Object raw) {
        List<Map<String, String>> slots = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> m)) continue;
                Map<String, String> slot = new LinkedHashMap<>();
                slot.put("start", SqlUtil.str(m.get("start")));
                slot.put("end", SqlUtil.str(m.get("end")));
                slots.add(slot);
            }
        }
        if (slots.isEmpty()) return null;
        List<int[]> ranges = new ArrayList<>();
        for (Map<String, String> slot : slots) {
            int[] range = slotRange(slot.get("start"), slot.get("end"));
            if (range == null) throw new BizException("售卖时段格式不正确，应为 HH:mm");
            if (range[0] >= range[1]) throw new BizException("售卖时段的结束时间必须晚于开始时间");
            ranges.add(range);
        }
        ranges.sort(Comparator.comparingInt(a -> a[0]));
        for (int i = 1; i < ranges.size(); i++) {
            if (ranges.get(i)[0] < ranges.get(i - 1)[1]) throw new BizException("售卖时段不能重叠");
        }
        slots.sort(Comparator.comparing(s -> s.get("start")));
        try {
            return JSON.writeValueAsString(slots);
        } catch (Exception e) {
            throw new BizException("售卖时段格式不正确");
        }
    }

    private String displayCode(Object raw) {
        if (!(raw instanceof List<?> list)) return "";
        List<String> picked = new ArrayList<>();
        for (String key : DISPLAY_CHANNELS.keySet()) {
            for (Object o : list) {
                if (key.equals(SqlUtil.str(o)) && !picked.contains(key)) picked.add(key);
            }
        }
        return String.join(",", picked);
    }

    private BigDecimal itemCostSum(Object rawGroups) {
        BigDecimal sum = BigDecimal.ZERO;
        if (!(rawGroups instanceof List<?> groups)) return sum;
        Set<Long> dishIds = new LinkedHashSet<>();
        for (Object g : groups) {
            if (!(g instanceof Map<?, ?> gm)) continue;
            Object items = gm.get("items");
            if (!(items instanceof List<?> list)) continue;
            for (Object i : list) {
                if (!(i instanceof Map<?, ?> im)) continue;
                long dishId = SqlUtil.longOf(im.get("dishId"));
                if (dishId > 0) dishIds.add(dishId);
            }
        }
        if (dishIds.isEmpty()) return sum;
        StringBuilder sql = new StringBuilder("SELECT id, cost_price FROM prod_dish WHERE tenant_id = ? AND id IN (")
                .append(placeholders(dishIds.size())).append(")");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.addAll(dishIds);
        Map<Long, BigDecimal> costs = new HashMap<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            costs.put(SqlUtil.longOf(r.get("id")), SqlUtil.dec(r.get("cost_price"), BigDecimal.ZERO));
        }
        for (Object g : groups) {
            if (!(g instanceof Map<?, ?> gm)) continue;
            Object items = gm.get("items");
            if (!(items instanceof List<?> list)) continue;
            for (Object i : list) {
                if (!(i instanceof Map<?, ?> im)) continue;
                long dishId = SqlUtil.longOf(im.get("dishId"));
                BigDecimal qty = SqlUtil.dec(im.get("quantity"), BigDecimal.ONE);
                sum = sum.add(costs.getOrDefault(dishId, BigDecimal.ZERO).multiply(qty));
            }
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    /** 固定套餐未填价格时按组内菜品（含规格）售价汇总 */
    private BigDecimal itemPriceSum(Object rawGroups) {
        BigDecimal sum = BigDecimal.ZERO;
        if (!(rawGroups instanceof List<?> groups)) return sum;
        Set<Long> dishIds = new LinkedHashSet<>();
        Set<Long> specIds = new LinkedHashSet<>();
        for (Object g : groups) {
            if (!(g instanceof Map<?, ?> gm)) continue;
            if (!(gm.get("items") instanceof List<?> items)) continue;
            for (Object i : items) {
                if (!(i instanceof Map<?, ?> im)) continue;
                long dishId = SqlUtil.longOf(im.get("dishId"));
                long specId = SqlUtil.longOf(im.get("specId"));
                if (dishId > 0) dishIds.add(dishId);
                if (specId > 0) specIds.add(specId);
            }
        }
        if (dishIds.isEmpty()) return sum;
        Map<Long, BigDecimal> dishPrices = new HashMap<>();
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.addAll(dishIds);
        for (Map<String, Object> r : jdbc.queryForList("SELECT id, sale_price FROM prod_dish WHERE tenant_id = ? AND id IN ("
                + placeholders(dishIds.size()) + ")", args.toArray())) {
            dishPrices.put(SqlUtil.longOf(r.get("id")), SqlUtil.dec(r.get("sale_price"), BigDecimal.ZERO));
        }
        Map<Long, BigDecimal> specPrices = new HashMap<>();
        if (!specIds.isEmpty()) {
            List<Object> specArgs = new ArrayList<>();
            specArgs.add(Ctx.tenantId());
            specArgs.addAll(specIds);
            for (Map<String, Object> r : jdbc.queryForList("SELECT id, price FROM prod_dish_spec WHERE tenant_id = ? AND id IN ("
                    + placeholders(specIds.size()) + ")", specArgs.toArray())) {
                specPrices.put(SqlUtil.longOf(r.get("id")), SqlUtil.dec(r.get("price"), BigDecimal.ZERO));
            }
        }
        for (Object g : groups) {
            if (!(g instanceof Map<?, ?> gm)) continue;
            if (!(gm.get("items") instanceof List<?> items)) continue;
            for (Object i : items) {
                if (!(i instanceof Map<?, ?> im)) continue;
                long dishId = SqlUtil.longOf(im.get("dishId"));
                long specId = SqlUtil.longOf(im.get("specId"));
                BigDecimal unitPrice = specId > 0 && specPrices.containsKey(specId)
                        ? specPrices.get(specId) : dishPrices.getOrDefault(dishId, BigDecimal.ZERO);
                BigDecimal qty = SqlUtil.dec(im.get("quantity"), BigDecimal.ONE);
                sum = sum.add(unitPrice.multiply(qty));
            }
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    private void saveGroups(long comboId, int comboType, Object rawGroups) {
        if (!(rawGroups instanceof List<?> groups) || groups.isEmpty()) {
            throw new BizException("套餐至少需要一个分组");
        }
        int groupSort = 0;
        for (Object g : groups) {
            if (!(g instanceof Map<?, ?> gm)) continue;
            groupSort++;
            String groupName = SqlUtil.str(gm.get("groupName")).trim();
            if (groupName.isEmpty()) groupName = "分组" + groupSort;
            if (groupName.length() > 30) throw new BizException("分组名称不能超过 30 字");
            boolean repeat = boolOf(gm.get("repeatAllowed"), false);
            Object rawItems = gm.get("items");
            if (!(rawItems instanceof List<?> items) || items.isEmpty()) {
                throw new BizException("「" + groupName + "」至少需要一个菜品");
            }
            long groupId = idGen.next();
            List<Map<String, Object>> rows = new ArrayList<>();
            Set<String> seen = new LinkedHashSet<>();
            BigDecimal totalQty = BigDecimal.ZERO;
            int sort = 0;
            for (Object i : items) {
                if (!(i instanceof Map<?, ?> im)) continue;
                sort++;
                long dishId = SqlUtil.longOf(im.get("dishId"));
                if (dishId <= 0) throw new BizException("「" + groupName + "」存在未选择的菜品行");
                Map<String, Object> dish = dishRow(dishId);
                if (dish == null) throw new BizException("菜品「" + dishId + "」已删除，请替换后再保存");
                if (SqlUtil.intOf(dish.get("status"), 1) != 1) {
                    throw new BizException("菜品「" + SqlUtil.str(dish.get("dish_name")) + "」已停用，请替换后再保存");
                }
                long specId = SqlUtil.longOf(im.get("specId"));
                String key = dishId + ":" + specId;
                if (!repeat && !seen.add(key)) {
                    throw new BizException("「" + groupName + "」中菜品「" + SqlUtil.str(dish.get("dish_name"))
                            + "」重复，请开启允许重复选择");
                }
                BigDecimal qty = SqlUtil.dec(im.get("quantity"), BigDecimal.ONE);
                if (qty.compareTo(BigDecimal.ZERO) <= 0) throw new BizException("菜品数量必须大于 0");
                String specName = "";
                BigDecimal itemPrice = SqlUtil.dec(dish.get("sale_price"), BigDecimal.ZERO);
                if (specId > 0) {
                    List<Map<String, Object>> specs = jdbc.queryForList("""
                            SELECT spec_name, price, status FROM prod_dish_spec
                            WHERE tenant_id = ? AND id = ? AND dish_id = ?
                            """, Ctx.tenantId(), specId, dishId);
                    if (specs.isEmpty() || SqlUtil.intOf(specs.get(0).get("status"), 1) != 1) {
                        throw new BizException("菜品「" + SqlUtil.str(dish.get("dish_name")) + "」的规格已失效，请重新选择");
                    }
                    specName = SqlUtil.str(specs.get(0).get("spec_name"));
                    itemPrice = SqlUtil.dec(specs.get(0).get("price"), itemPrice);
                }
                BigDecimal addPrice = comboType == 1 ? BigDecimal.ZERO : SqlUtil.dec(im.get("addPrice"), BigDecimal.ZERO);
                BigDecimal reducePrice = comboType == 1 ? BigDecimal.ZERO
                        : SqlUtil.dec(im.get("reducePrice"), BigDecimal.ZERO).abs().negate();
                if (comboType == 2 && reducePrice.compareTo(BigDecimal.ZERO) > 0) {
                    reducePrice = reducePrice.negate();
                }
                totalQty = totalQty.add(qty);
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("dishId", dishId);
                row.put("specId", specId);
                row.put("specName", specName);
                row.put("quantity", qty);
                row.put("unit", SqlUtil.str(dish.get("unit_name")));
                row.put("price", itemPrice.setScale(2, RoundingMode.HALF_UP));
                row.put("addPrice", addPrice.setScale(2, RoundingMode.HALF_UP));
                row.put("reducePrice", reducePrice.setScale(2, RoundingMode.HALF_UP));
                row.put("required", boolOf(im.get("required"), false));
                row.put("sort", sort);
                rows.add(row);
            }
            if (rows.isEmpty()) throw new BizException("「" + groupName + "」至少需要一个菜品");
            int selectCount = comboType == 1 ? totalQty.intValue() : SqlUtil.intOf(gm.get("selectCount"), 1);
            if (comboType == 2) {
                if (selectCount <= 0) throw new BizException("「" + groupName + "」的必选数量必须大于 0");
                if (BigDecimal.valueOf(selectCount).compareTo(totalQty) > 0) {
                    throw new BizException("「" + groupName + "」的必选数量不能超过组内菜品总份数");
                }
            }
            jdbc.update("""
                    INSERT INTO combo_group (id, tenant_id, combo_id, group_name, select_count, repeat_allowed, select_mode, sort)
                    VALUES (?,?,?,?,?,?,?,?)
                    """, groupId, Ctx.tenantId(), comboId, groupName, selectCount, repeat ? 1 : 0, "qty", groupSort);
            for (Map<String, Object> row : rows) {
                jdbc.update("""
                        INSERT INTO combo_item (id, tenant_id, combo_id, group_id, dish_id, spec_id, spec_name,
                            quantity, unit, price, add_price, reduce_price, is_required, sort)
                        VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                        """, idGen.next(), Ctx.tenantId(), comboId, groupId, row.get("dishId"), row.get("specId"),
                        row.get("specName"), row.get("quantity"), row.get("unit"), row.get("price"),
                        row.get("addPrice"), row.get("reducePrice"), Boolean.TRUE.equals(row.get("required")) ? 1 : 0,
                        row.get("sort"));
            }
        }
    }

    private Map<String, Object> dishRow(long dishId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, dish_name, unit_name, sale_price, cost_price, status
                FROM prod_dish WHERE tenant_id = ? AND id = ? AND deleted_flag = 0
                """, Ctx.tenantId(), dishId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private String checkName(Object raw) {
        String name = SqlUtil.str(raw).trim();
        if (name.length() < 2) throw new BizException("套餐名称至少 2 个字");
        if (name.length() > 30) throw new BizException("套餐名称不能超过 30 个字");
        return name;
    }

    private String checkPosCode(Object raw, Long excludeId) {
        String code = SqlUtil.str(raw).trim();
        if (code.isEmpty()) return "";
        if (code.length() > 32) throw new BizException("点菜宝编码不能超过 32 个字符");
        String sql = "SELECT COUNT(*) FROM prod_combo WHERE tenant_id = ? AND pos_code = ? AND deleted_flag = 0"
                + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), code)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), code, excludeId);
        if (count != null && count > 0) throw new BizException("点菜宝编码「" + code + "」已存在");
        return code;
    }

    private void checkComboType(int comboType) {
        if (comboType != 1 && comboType != 2) throw new BizException("套餐类型不正确");
    }

    private void assertNameUnique(String name, long storeId, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM prod_combo WHERE tenant_id = ? AND store_id = ? AND combo_name = ? "
                + "AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name, excludeId);
        if (count != null && count > 0) throw new BizException("同一门店下套餐名称「" + name + "」已存在");
    }

    private void assertStore(long storeId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM sys_store WHERE tenant_id = ? AND id = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId(), storeId);
        if (count == null || count == 0) throw new BizException("门店不存在");
    }

    private Map<String, Object> load(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT c.*, cat.category_name, st.store_name
                FROM prod_combo c
                LEFT JOIN prod_category cat ON cat.id = c.category_id AND cat.tenant_id = c.tenant_id
                LEFT JOIN sys_store st ON st.id = c.store_id
                WHERE c.id = ? AND c.tenant_id = ? AND c.deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("套餐不存在或已删除");
        return rows.get(0);
    }

    private void assertVisible(Map<String, Object> row) {
        if (!storeScoped()) return;
        long storeId = SqlUtil.longOf(row.get("store_id"));
        if (storeId != 0 && storeId != requireStore()) throw new BizException("无权查看其他门店的套餐");
    }

    private void assertWritable(Map<String, Object> row) {
        if (!storeScoped()) return;
        long storeId = SqlUtil.longOf(row.get("store_id"));
        if (storeId != requireStore()) throw new BizException("总部下发的套餐门店仅可查看");
    }

    private long countOrders(long comboId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM trade_order_item WHERE tenant_id = ? AND combo_id = ?
                """, Long.class, Ctx.tenantId(), comboId);
        return count == null ? 0 : count;
    }

    private String comboName(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT combo_name FROM prod_combo WHERE id = ? AND tenant_id = ?
                """, id, Ctx.tenantId());
        return rows.isEmpty() ? "" : SqlUtil.str(rows.get(0).get("combo_name"));
    }

    private Set<Long> categoryWithChildren(long categoryId) {
        Map<Long, List<Long>> children = new HashMap<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT id, parent_id FROM prod_category WHERE tenant_id = ? AND deleted_flag = 0
                """, Ctx.tenantId())) {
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

    private BigDecimal money(Object v) {
        BigDecimal d = SqlUtil.dec(v, BigDecimal.ZERO);
        if (d.compareTo(BigDecimal.ZERO) < 0) throw new BizException("金额不能为负数");
        return d.setScale(2, RoundingMode.HALF_UP);
    }

    private boolean boolOf(Object v, boolean def) {
        if (v == null) return def;
        if (v instanceof Boolean b) return b;
        String s = String.valueOf(v);
        if (s.isEmpty()) return def;
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    private Object timestamp(Object v) {
        String s = SqlUtil.str(v);
        if (s.isEmpty()) return null;
        try {
            String text = s.replace("T", " ");
            if (text.length() == 16) text += ":00";
            return Timestamp.valueOf(text);
        } catch (Exception e) {
            return null;
        }
    }

    private String extOf(String filename) {
        if (filename == null) return "";
        int i = filename.lastIndexOf('.');
        return i < 0 ? "" : filename.substring(i + 1).toLowerCase();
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

package com.chainpos.dish;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class DishService {
    private static final int MAX_IMPORT_ROWS = 500;
    private static final long MAX_IMPORT_SIZE = 5L * 1024 * 1024;
    private static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;
    private static final long MAX_ZIP_SIZE = 50L * 1024 * 1024;
    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "webp");

    /** 菜品属性：JSON 键 -> 数据库列 */
    static final Map<String, String> ATTRS = new LinkedHashMap<>();
    static {
        ATTRS.put("discountable", "attr_discountable");
        ATTRS.put("kitchenPrint", "attr_kitchen_print");
        ATTRS.put("labelPrint", "attr_label_print");
        ATTRS.put("points", "attr_points");
        ATTRS.put("minCharge", "attr_min_charge");
        ATTRS.put("giftable", "attr_giftable");
        ATTRS.put("marketPrice", "attr_market_price");
        ATTRS.put("stock", "attr_stock");
        ATTRS.put("scanDineIn", "attr_scan_dine_in");
        ATTRS.put("recommend", "attr_recommend");
        ATTRS.put("weigh", "attr_weigh");
        ATTRS.put("directSale", "attr_direct_sale");
        ATTRS.put("serviceFee", "attr_service_fee");
        ATTRS.put("multiEat", "attr_multi_eat");
        ATTRS.put("giftPay", "attr_gift_pay");
    }

    static final Map<String, String> CHANNELS = new LinkedHashMap<>();
    static {
        CHANNELS.put("channelPos", "channel_pos");
        CHANNELS.put("channelScan", "channel_scan");
        CHANNELS.put("channelPad", "channel_pad");
        CHANNELS.put("channelStaff", "channel_staff");
    }

    static final Map<String, String> CHANNEL_LABELS = new LinkedHashMap<>();
    static {
        CHANNEL_LABELS.put("channelPos", "收银POS");
        CHANNEL_LABELS.put("channelScan", "扫码点餐");
        CHANNEL_LABELS.put("channelPad", "平板端");
        CHANNEL_LABELS.put("channelStaff", "员工端");
    }

    static final Map<String, String> ATTR_LABELS = new LinkedHashMap<>();
    static {
        ATTR_LABELS.put("discountable", "可折扣");
        ATTR_LABELS.put("kitchenPrint", "厨打标记");
        ATTR_LABELS.put("labelPrint", "打印标签");
        ATTR_LABELS.put("points", "积分");
        ATTR_LABELS.put("minCharge", "计低消");
        ATTR_LABELS.put("giftable", "可赠送");
        ATTR_LABELS.put("marketPrice", "时价菜");
        ATTR_LABELS.put("stock", "计库存");
        ATTR_LABELS.put("scanDineIn", "扫码限堂食");
        ATTR_LABELS.put("recommend", "推荐菜");
        ATTR_LABELS.put("weigh", "称重菜");
        ATTR_LABELS.put("directSale", "直销商品");
        ATTR_LABELS.put("serviceFee", "收服务费");
        ATTR_LABELS.put("multiEat", "一菜多吃");
        ATTR_LABELS.put("giftPay", "赠金结账");
    }

    private final JdbcTemplate jdbc;
    private final IdGen idGen;
    private final Path uploadRoot;

    public DishService(JdbcTemplate jdbc, IdGen idGen,
                       @Value("${app.upload-dir:./data/uploads}") String uploadDir) {
        this.jdbc = jdbc;
        this.idGen = idGen;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    // ==================== 列表 ====================

    public Map<String, Object> list(Map<String, Object> q) {
        boolean storeScoped = storeScoped();
        long scopeStore = storeScoped ? requireStore() : 0L;
        long categoryId = SqlUtil.longOf(q.get("categoryId"));
        int dishType = SqlUtil.intOf(q.get("dishType"), 0);
        int status = q.get("status") == null || String.valueOf(q.get("status")).isBlank()
                ? 1 : SqlUtil.intOf(q.get("status"), 1);
        String keyword = SqlUtil.str(q.get("keyword"));
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        String saleExpr = storeScoped ? "COALESCE(NULLIF(sd.sale_price,0), d.sale_price)" : "d.sale_price";
        String memberExpr = storeScoped ? "COALESCE(NULLIF(sd.member_price,0), d.member_price)" : "d.member_price";
        String statusExpr = storeScoped
                ? "CASE WHEN d.status = 0 THEN 0 WHEN sd.sale_status IS NULL THEN d.status ELSE sd.sale_status END"
                : "d.status";

        StringBuilder where = new StringBuilder(" WHERE d.tenant_id = ? AND d.deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped) {
            where.append(" AND (d.store_id = 0 OR d.store_id = ?)");
            args.add(scopeStore);
        }
        if (categoryId > 0) {
            Set<Long> ids = categoryWithChildren(categoryId);
            where.append(" AND d.category_id IN (").append(placeholders(ids.size())).append(")");
            args.addAll(ids);
        }
        if (dishType > 0) {
            where.append(" AND d.dish_type = ?");
            args.add(dishType);
        }
        if (status == 0 || status == 1) {
            where.append(" AND ").append(statusExpr).append(" = ?");
            args.add(status);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND (d.dish_name LIKE ? OR d.dish_code LIKE ? OR d.pinyin_code LIKE ?)");
            String like = "%" + keyword + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        BigDecimal priceMin = SqlUtil.dec(q.get("priceMin"), null);
        BigDecimal priceMax = SqlUtil.dec(q.get("priceMax"), null);
        if (priceMin != null) {
            where.append(" AND ").append(saleExpr).append(" >= ?");
            args.add(priceMin);
        }
        if (priceMax != null) {
            where.append(" AND ").append(saleExpr).append(" <= ?");
            args.add(priceMax);
        }
        if (q.get("hasPractice") != null && !String.valueOf(q.get("hasPractice")).isBlank()) {
            boolean has = SqlUtil.intOf(q.get("hasPractice"), 0) == 1;
            where.append(has ? " AND EXISTS" : " AND NOT EXISTS")
                    .append(" (SELECT 1 FROM prod_dish_practice_group g WHERE g.dish_id = d.id AND g.tenant_id = d.tenant_id)");
        }
        if (q.get("multiSpec") != null && !String.valueOf(q.get("multiSpec")).isBlank()) {
            boolean has = SqlUtil.intOf(q.get("multiSpec"), 0) == 1;
            where.append(has ? " AND EXISTS" : " AND NOT EXISTS")
                    .append(" (SELECT 1 FROM prod_dish_spec s WHERE s.dish_id = d.id AND s.tenant_id = d.tenant_id)");
        }
        String from = SqlUtil.str(q.get("createdFrom"));
        if (!from.isEmpty()) {
            where.append(" AND d.created_at >= ?");
            args.add(java.sql.Timestamp.valueOf(from + " 00:00:00"));
        }
        String to = SqlUtil.str(q.get("createdTo"));
        if (!to.isEmpty()) {
            where.append(" AND d.created_at <= ?");
            args.add(java.sql.Timestamp.valueOf(to + " 23:59:59"));
        }
        long storeFilter = SqlUtil.longOf(q.get("storeId"));
        if (!storeScoped && storeFilter > 0) {
            where.append(" AND d.store_id = ?");
            args.add(storeFilter);
        }

        String baseFrom = """
                FROM prod_dish d
                LEFT JOIN prod_category c ON c.id = d.category_id AND c.tenant_id = d.tenant_id
                LEFT JOIN sys_store st ON st.id = d.store_id
                """;
        if (storeScoped) {
            baseFrom += " LEFT JOIN prod_store_dish sd ON sd.dish_id = d.id AND sd.store_id = " + scopeStore + " ";
        }

        Long total = jdbc.queryForObject("SELECT COUNT(*) " + baseFrom + where, Long.class, args.toArray());
        Map<String, String> sortMap = new HashMap<>();
        sortMap.put("dishCode", "d.dish_code");
        sortMap.put("dishName", "d.dish_name");
        sortMap.put("categoryName", "c.category_name");
        sortMap.put("unitName", "d.unit_name");
        sortMap.put("pinyinCode", "d.pinyin_code");
        sortMap.put("salePrice", saleExpr);
        sortMap.put("memberPrice", memberExpr);
        sortMap.put("status", statusExpr);
        sortMap.put("sortNo", "d.sort");
        String sortField = SqlUtil.str(q.get("sortField"));
        String sortOrder = SqlUtil.str(q.get("sortOrder")).toLowerCase();
        String orderBy;
        if (!sortField.isEmpty() && sortMap.containsKey(sortField) && (sortOrder.equals("asc") || sortOrder.equals("desc"))) {
            orderBy = " ORDER BY " + sortMap.get(sortField) + ("desc".equals(sortOrder) ? " DESC" : " ASC") + ", d.id";
        } else {
            orderBy = " ORDER BY d.sort, d.id";
        }

        String select = "SELECT d.id, d.store_id, d.category_id, d.dish_code, d.dish_name, d.pinyin_code, d.dish_type, "
                + saleExpr + " AS eff_sale_price, "
                + memberExpr + " AS eff_member_price, "
                + (storeScoped ? "COALESCE(NULLIF(sd.member_price2,0), d.member_price2)" : "d.member_price2") + " AS eff_member_price2, "
                + (storeScoped ? "COALESCE(NULLIF(sd.member_price3,0), d.member_price3)" : "d.member_price3") + " AS eff_member_price3, "
                + "d.cost_price, d.unit_id, d.unit_name, d.min_qty, d.step_qty, d.image_url, d.description, "
                + "d.attr_market_price, c.category_name, st.store_name, d.hq_locked, "
                + "d.channel_pos, d.channel_scan, d.channel_pad, d.channel_staff, "
                + "d.attr_discountable, d.attr_kitchen_print, d.attr_label_print, d.attr_points, "
                + "d.attr_min_charge, d.attr_giftable, d.attr_stock, d.attr_scan_dine_in, "
                + "d.attr_recommend, d.attr_weigh, d.attr_direct_sale, d.attr_service_fee, "
                + "d.attr_multi_eat, d.attr_gift_pay, "
                + statusExpr + " AS eff_status ";

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) (page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
                select + baseFrom + where + orderBy + " LIMIT ? OFFSET ?", pageArgs.toArray());

        List<Long> dishIds = new ArrayList<>();
        for (Map<String, Object> r : rows) dishIds.add(SqlUtil.longOf(r.get("id")));
        Map<Long, String> specSummary = specSummary(dishIds);

        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            long id = SqlUtil.longOf(r.get("id"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("storeId", SqlUtil.longOf(r.get("store_id")));
            m.put("storeName", r.get("store_name"));
            m.put("categoryId", SqlUtil.longOf(r.get("category_id")));
            m.put("categoryName", r.get("category_name"));
            m.put("dishCode", r.get("dish_code"));
            m.put("dishName", r.get("dish_name"));
            m.put("pinyinCode", r.get("pinyin_code"));
            m.put("dishType", SqlUtil.intOf(r.get("dish_type"), 1));
            m.put("salePrice", r.get("eff_sale_price"));
            m.put("memberPrice", r.get("eff_member_price"));
            m.put("memberPrice2", r.get("eff_member_price2"));
            m.put("memberPrice3", r.get("eff_member_price3"));
            m.put("costPrice", r.get("cost_price"));
            m.put("unitId", SqlUtil.longOf(r.get("unit_id")));
            m.put("unitName", r.get("unit_name"));
            m.put("minQty", r.get("min_qty"));
            m.put("stepQty", r.get("step_qty"));
            m.put("imageUrl", r.get("image_url"));
            m.put("description", r.get("description"));
            m.put("specSummary", specSummary.getOrDefault(id, ""));
            m.put("marketPrice", SqlUtil.intOf(r.get("attr_market_price"), 0) == 1);
            for (Map.Entry<String, String> e : CHANNELS.entrySet()) {
                m.put(e.getKey(), SqlUtil.intOf(r.get(e.getValue()), 1) == 1);
            }
            for (Map.Entry<String, String> e : ATTRS.entrySet()) {
                m.put(e.getKey(), SqlUtil.intOf(r.get(e.getValue()), 0) == 1);
            }
            m.put("status", SqlUtil.intOf(r.get("eff_status"), 1));
            m.put("hqLocked", SqlUtil.intOf(r.get("hq_locked"), 0) == 1);
            records.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        return out;
    }

    public Map<String, Object> nextCode() {
        long storeId = storeScoped() ? requireStore() : 0L;
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM prod_dish WHERE tenant_id = ? AND store_id = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId(), storeId);
        long seq = (count == null ? 0 : count) + 1;
        String code;
        while (true) {
            code = String.format("D%04d", seq);
            Long exists = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM prod_dish WHERE tenant_id = ? AND store_id = ? AND dish_code = ?
                    """, Long.class, Ctx.tenantId(), storeId, code);
            if (exists == null || exists == 0) break;
            seq++;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dishCode", code);
        return out;
    }

    public Map<String, Object> pinyin(String name) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pinyinCode", PinyinUtil.initials(name));
        return out;
    }

    // ==================== 详情 ====================

    public Map<String, Object> detail(long id) {
        Map<String, Object> row = loadDish(id);
        return detailOf(row);
    }

    private Map<String, Object> detailOf(Map<String, Object> row) {
        long id = SqlUtil.longOf(row.get("id"));
        boolean scoped = storeScoped();
        long scopeStore = scoped ? requireStore() : 0L;
        Map<String, Object> override = null;
        if (scoped) {
            List<Map<String, Object>> list = jdbc.queryForList("""
                    SELECT * FROM prod_store_dish WHERE tenant_id = ? AND store_id = ? AND dish_id = ?
                    """, Ctx.tenantId(), scopeStore, id);
            override = list.isEmpty() ? null : list.get(0);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("storeId", SqlUtil.longOf(row.get("store_id")));
        m.put("storeName", storeName(SqlUtil.longOf(row.get("store_id"))));
        m.put("categoryId", SqlUtil.longOf(row.get("category_id")));
        m.put("categoryName", categoryName(SqlUtil.longOf(row.get("category_id"))));
        m.put("dishCode", row.get("dish_code"));
        m.put("dishName", row.get("dish_name"));
        m.put("pinyinCode", row.get("pinyin_code"));
        m.put("dishType", SqlUtil.intOf(row.get("dish_type"), 1));
        m.put("salePrice", storeScoped() ? effective(override, "sale_price", row.get("sale_price")) : row.get("sale_price"));
        m.put("memberPrice1", storeScoped() ? effective(override, "member_price", row.get("member_price")) : row.get("member_price"));
        m.put("memberPrice2", storeScoped() ? effective(override, "member_price2", row.get("member_price2")) : row.get("member_price2"));
        m.put("memberPrice3", storeScoped() ? effective(override, "member_price3", row.get("member_price3")) : row.get("member_price3"));
        m.put("costPrice", row.get("cost_price"));
        m.put("unitId", SqlUtil.longOf(row.get("unit_id")));
        m.put("unitName", row.get("unit_name"));
        m.put("barcode", row.get("barcode"));
        m.put("description", row.get("description"));
        m.put("minQty", row.get("min_qty"));
        m.put("stepQty", row.get("step_qty"));
        m.put("orderLimitQty", SqlUtil.intOf(row.get("order_limit_qty"), 0));
        m.put("commissionType", SqlUtil.intOf(row.get("commission_type"), 0));
        m.put("commissionValue", row.get("commission_value"));
        m.put("planId", SqlUtil.longOf(row.get("plan_id")));
        m.put("packFeeType", SqlUtil.intOf(row.get("pack_fee_type"), 1));
        m.put("financeCategory", row.get("finance_category"));
        m.put("imageUrl", row.get("image_url"));
        m.put("bannerImageUrl", row.get("banner_image_url"));
        for (Map.Entry<String, String> e : CHANNELS.entrySet()) {
            m.put(e.getKey(), SqlUtil.intOf(row.get(e.getValue()), 1) == 1);
        }
        for (Map.Entry<String, String> e : ATTRS.entrySet()) {
            m.put(e.getKey(), SqlUtil.intOf(row.get(e.getValue()), 0) == 1);
        }
        m.put("saleDateType", SqlUtil.intOf(row.get("sale_date_type"), 0));
        m.put("saleStart", row.get("sale_start"));
        m.put("saleEnd", row.get("sale_end"));
        m.put("hqLocked", SqlUtil.intOf(row.get("hq_locked"), 0) == 1);
        m.put("status", storeScoped()
                ? (SqlUtil.intOf(row.get("status"), 1) == 0 ? 0
                   : (override == null ? SqlUtil.intOf(row.get("status"), 1) : SqlUtil.intOf(override.get("sale_status"), 1)))
                : SqlUtil.intOf(row.get("status"), 1));
        m.put("sortNo", SqlUtil.intOf(row.get("sort"), 0));
        m.put("kitchenType", row.get("kitchen_type"));
        m.put("remark", row.get("remark"));
        boolean storeLimited = storeScoped() && SqlUtil.longOf(row.get("store_id")) == 0;
        m.put("storeLimited", storeLimited);
        m.put("readOnly", storeScoped() && SqlUtil.intOf(row.get("hq_locked"), 0) == 1);
        m.put("practiceGroups", practiceGroups(id));
        m.put("specs", specs(id));
        return m;
    }

    // ==================== 新增 / 修改 ====================

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        long storeId = storeScoped() ? requireStore() : SqlUtil.longOf(body.get("storeId"));
        String code = checkCode(body.get("dishCode"));
        assertCodeUnique(code, storeId, null);
        long id = insertDish(body, storeId, null);
        savePractices(id, body.get("practiceGroups"));
        saveSpecs(id, body.get("specs"));
        syncStoreRows(id, storeId, null);
        return detail(id);
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = loadDish(id);
        assertWritable(row);
        if (storeScoped() && SqlUtil.longOf(row.get("store_id")) == 0) {
            return updateStorePrice(id, body, row);
        }
        String code = checkCode(body.get("dishCode"));
        assertCodeUnique(code, SqlUtil.longOf(row.get("store_id")), id);
        insertDish(body, SqlUtil.longOf(row.get("store_id")), id);
        savePractices(id, body.get("practiceGroups"));
        saveSpecs(id, body.get("specs"));
        syncStoreRows(id, SqlUtil.longOf(row.get("store_id")), row);
        return detail(id);
    }

    /** 门店编辑总部下发菜品：仅覆盖售价、会员价、售卖状态（写 prod_store_dish）。 */
    private Map<String, Object> updateStorePrice(long dishId, Map<String, Object> body, Map<String, Object> dish) {
        long storeId = requireStore();
        BigDecimal sale = money(body.get("salePrice"), dec(dish.get("sale_price")));
        BigDecimal m1 = money(body.get("memberPrice1"), dec(dish.get("member_price")));
        BigDecimal m2 = money(body.get("memberPrice2"), dec(dish.get("member_price2")));
        BigDecimal m3 = money(body.get("memberPrice3"), dec(dish.get("member_price3")));
        int status = body.get("status") == null ? SqlUtil.intOf(dish.get("status"), 1)
                : (SqlUtil.intOf(body.get("status"), 1) == 1 ? 1 : 0);
        upsertStoreDish(dishId, storeId, sale, m1, m2, m3, status);
        return detail(dishId);
    }

    public Map<String, Object> updateStatus(long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确");
        Map<String, Object> row = loadDish(id);
        assertWritable(row);
        if (storeScoped() && SqlUtil.longOf(row.get("store_id")) == 0) {
            List<Map<String, Object>> exists = jdbc.queryForList("""
                    SELECT sale_price, member_price, member_price2, member_price3 FROM prod_store_dish
                    WHERE tenant_id = ? AND store_id = ? AND dish_id = ?
                    """, Ctx.tenantId(), requireStore(), id);
            Map<String, Object> cur = exists.isEmpty() ? row : exists.get(0);
            upsertStoreDish(id, requireStore(),
                    exists.isEmpty() ? dec(row.get("sale_price")) : dec(cur.get("sale_price")),
                    exists.isEmpty() ? dec(row.get("member_price")) : dec(cur.get("member_price")),
                    exists.isEmpty() ? dec(row.get("member_price2")) : dec(cur.get("member_price2")),
                    exists.isEmpty() ? dec(row.get("member_price3")) : dec(cur.get("member_price3")),
                    status);
        } else {
            jdbc.update("UPDATE prod_dish SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                    status, id, Ctx.tenantId());
            if (storeScoped()) {
                jdbc.update("""
                        UPDATE prod_store_dish SET sale_status = ?, updated_at = CURRENT_TIMESTAMP
                        WHERE tenant_id = ? AND store_id = ? AND dish_id = ?
                        """, status, Ctx.tenantId(), requireStore(), id);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", String.valueOf(id));
        out.put("status", status);
        return out;
    }

    @Transactional
    public void delete(long id) {
        Map<String, Object> row = loadDish(id);
        assertWritable(row);
        long used = countOrderItems(id);
        if (used > 0) throw new BizException("该菜品存在销售或订单记录，建议改为停用");
        removeChildren(id);
        jdbc.update("UPDATE prod_dish SET deleted_flag = 1, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                id, Ctx.tenantId());
        jdbc.update("DELETE FROM prod_store_dish WHERE tenant_id = ? AND dish_id = ?", Ctx.tenantId(), id);
    }

    @Transactional
    public Map<String, Object> batchDelete(List<Object> ids) {
        List<Map<String, Object>> failures = new ArrayList<>();
        int success = 0;
        for (Object o : ids) {
            long id = SqlUtil.longOf(o);
            try {
                delete(id);
                success++;
            } catch (BizException e) {
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("id", String.valueOf(id));
                f.put("dishName", dishNameOrEmpty(id));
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

    // ==================== 批量编辑 ====================

    @Transactional
    public Map<String, Object> batchUpdate(Map<String, Object> body) {
        List<Long> ids = resolveIds(body);
        if (ids.isEmpty()) throw new BizException("请先勾选要编辑的菜品");
        if (!(body.get("fields") instanceof Map<?, ?> fields) || fields.isEmpty()) {
            throw new BizException("请勾选需要覆盖的字段");
        }
        List<Map<String, Object>> failures = new ArrayList<>();
        int updated = 0;
        for (Long id : ids) {
            Map<String, Object> row;
            try {
                row = loadDish(id);
            } catch (BizException e) {
                failures.add(skip(id, "", e.getMessage()));
                continue;
            }
            try {
                applyBatchFields(row, fields);
                updated++;
            } catch (BizException e) {
                failures.add(skip(id, SqlUtil.str(row.get("dish_name")), e.getMessage()));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("updatedCount", updated);
        out.put("skippedCount", failures.size());
        out.put("skipped", failures);
        return out;
    }

    private void applyBatchFields(Map<String, Object> row, Map<?, ?> fields) {
        long id = SqlUtil.longOf(row.get("id"));
        if (storeScoped() && SqlUtil.intOf(row.get("hq_locked"), 0) == 1) {
            throw new BizException("总部已锁定该菜品，门店不可修改");
        }
        boolean hqDish = SqlUtil.longOf(row.get("store_id")) == 0;
        boolean storePriceOnly = storeScoped() && hqDish;
        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        Map<String, String> columns = new LinkedHashMap<>();
        columns.put("categoryId", "category_id");
        columns.put("salePrice", "sale_price");
        columns.put("memberPrice1", "member_price");
        columns.put("memberPrice2", "member_price2");
        columns.put("memberPrice3", "member_price3");
        columns.put("costPrice", "cost_price");
        columns.put("commissionType", "commission_type");
        columns.put("commissionValue", "commission_value");
        columns.put("packFeeType", "pack_fee_type");
        columns.put("planId", "plan_id");
        columns.put("financeCategory", "finance_category");
        columns.put("status", "status");
        columns.put("saleDateType", "sale_date_type");
        columns.put("saleStart", "sale_start");
        columns.put("saleEnd", "sale_end");

        List<BigDecimal> prices = new ArrayList<>();
        int statusValue = -1;
        for (Map.Entry<?, ?> e : fields.entrySet()) {
            String key = String.valueOf(e.getKey());
            Object value = e.getValue();
            if (value == null) continue;
            if (ATTRS.containsKey(key)) {
                if (storePriceOnly) continue;
                columns.put(key, ATTRS.get(key));
                sets.add(ATTRS.get(key) + " = ?");
                args.add(SqlUtil.intOf(value, 0) == 1 ? 1 : 0);
                continue;
            }
            if ("status".equals(key)) {
                statusValue = SqlUtil.intOf(value, 1) == 1 ? 1 : 0;
                continue;
            }
            if (!columns.containsKey(key)) continue;
            if (storePriceOnly && !Set.of("salePrice", "memberPrice1", "memberPrice2", "memberPrice3").contains(key)) {
                continue;
            }
            String column = columns.get(key);
            if (column.endsWith("price") || column.startsWith("commission_value")
                    || Set.of("member_price", "member_price2", "member_price3", "cost_price").contains(column)) {
                BigDecimal d = money(value, null);
                if (d == null) continue;
                sets.add(column + " = ?");
                args.add(d);
                prices.add(d);
            } else if ("sale_start".equals(column) || "sale_end".equals(column)) {
                sets.add(column + " = ?");
                args.add(SqlUtil.str(value).isEmpty() ? null : java.sql.Timestamp.valueOf(SqlUtil.str(value).replace("T", " ")));
            } else if ("finance_category".equals(column)) {
                sets.add(column + " = ?");
                args.add(SqlUtil.str(value));
            } else {
                sets.add(column + " = ?");
                args.add(SqlUtil.longOf(value));
            }
        }
        if (storePriceOnly) {
            BigDecimal sale = fields.containsKey("salePrice") ? money(fields.get("salePrice"), null) : null;
            BigDecimal m1 = fields.containsKey("memberPrice1") ? money(fields.get("memberPrice1"), null) : null;
            BigDecimal m2 = fields.containsKey("memberPrice2") ? money(fields.get("memberPrice2"), null) : null;
            BigDecimal m3 = fields.containsKey("memberPrice3") ? money(fields.get("memberPrice3"), null) : null;
            if (sale == null && m1 == null && m2 == null && m3 == null && statusValue < 0) {
                throw new BizException("门店仅可修改售价、会员价与状态");
            }
            upsertStoreDish(id, requireStore(),
                    sale == null ? dec(row.get("sale_price")) : sale,
                    m1 == null ? dec(row.get("member_price")) : m1,
                    m2 == null ? dec(row.get("member_price2")) : m2,
                    m3 == null ? dec(row.get("member_price3")) : m3,
                    statusValue < 0 ? SqlUtil.intOf(row.get("status"), 1) : statusValue);
            return;
        }
        if (statusValue >= 0) {
            sets.add("status = ?");
            args.add(statusValue);
        }
        if (sets.isEmpty()) throw new BizException("请勾选需要覆盖的字段");
        sets.add("updated_at = CURRENT_TIMESTAMP");
        args.add(id);
        args.add(Ctx.tenantId());
        jdbc.update("UPDATE prod_dish SET " + String.join(", ", sets) + " WHERE id = ? AND tenant_id = ?",
                args.toArray());
        if (storeScoped()) {
            jdbc.update("""
                    UPDATE prod_store_dish SET sale_status = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE tenant_id = ? AND store_id = ? AND dish_id = ?
                    """, statusValue >= 0 ? statusValue : SqlUtil.intOf(row.get("status"), 1),
                    Ctx.tenantId(), requireStore(), id);
        }
    }

    // ==================== 批量关联做法 / 排序 / 改价 ====================

    @Transactional
    public Map<String, Object> batchPractice(Map<String, Object> body) {
        List<Long> ids = resolveIds(body);
        if (ids.isEmpty()) throw new BizException("请先勾选要编辑的菜品");
        List<Object> practiceIds = new ArrayList<>();
        if (body.get("practiceIds") instanceof List<?> list) practiceIds.addAll(list);
        if (practiceIds.isEmpty()) throw new BizException("请选择要关联的做法");
        String groupName = SqlUtil.str(body.get("groupName"));
        if (groupName.isEmpty()) groupName = "做法";
        int updated = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        for (Long id : ids) {
            try {
                Map<String, Object> row = loadDish(id);
                assertWritable(row);
                Set<Long> existing = new HashSet<>();
                List<Map<String, Object>> groups = jdbc.queryForList("""
                        SELECT id, group_name FROM prod_dish_practice_group
                        WHERE tenant_id = ? AND dish_id = ? ORDER BY sort, id
                        """, Ctx.tenantId(), id);
                Long groupId = null;
                for (Map<String, Object> g : groups) {
                    if (groupName.equals(SqlUtil.str(g.get("group_name")))) {
                        groupId = SqlUtil.longOf(g.get("id"));
                        for (Map<String, Object> it : jdbc.queryForList("""
                                SELECT practice_id FROM prod_dish_practice_item WHERE group_id = ?
                                """, groupId)) {
                            existing.add(SqlUtil.longOf(it.get("practice_id")));
                        }
                    }
                }
                if (groupId == null) {
                    groupId = idGen.next();
                    jdbc.update("""
                            INSERT INTO prod_dish_practice_group (id, tenant_id, dish_id, group_name, required_flag, max_select, sort, created_at)
                            VALUES (?,?,?,?,0,0,?,CURRENT_TIMESTAMP)
                            """, groupId, Ctx.tenantId(), id, groupName, groups.size() + 1);
                }
                int sort = existing.size() + 1;
                for (Object po : practiceIds) {
                    long pid = SqlUtil.longOf(po);
                    if (pid <= 0 || existing.contains(pid)) continue;
                    List<Map<String, Object>> dict = jdbc.queryForList("""
                            SELECT practice_name, add_type, add_amount FROM prod_practice
                            WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                            """, pid, Ctx.tenantId());
                    if (dict.isEmpty()) continue;
                    Map<String, Object> d = dict.get(0);
                    jdbc.update("""
                            INSERT INTO prod_dish_practice_item (id, tenant_id, group_id, practice_id, practice_name,
                                add_type, add_amount, is_default, sort, created_at)
                            VALUES (?,?,?,?,?,?,?,0,?,CURRENT_TIMESTAMP)
                            """, idGen.next(), Ctx.tenantId(), groupId, pid, d.get("practice_name"),
                            SqlUtil.intOf(d.get("add_type"), 0), dec(d.get("add_amount")), sort++);
                    existing.add(pid);
                }
                updated++;
            } catch (BizException e) {
                failures.add(skip(id, dishNameOrEmpty(id), e.getMessage()));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("updatedCount", updated);
        out.put("skippedCount", failures.size());
        out.put("skipped", failures);
        return out;
    }

    @Transactional
    public Map<String, Object> saveSort(Map<String, Object> body) {
        List<Long> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) {
            for (Object o : list) {
                long id = SqlUtil.longOf(o);
                if (id > 0 && !ids.contains(id)) ids.add(id);
            }
        }
        if (ids.isEmpty()) throw new BizException("请先选择要排序的菜品");
        long categoryId = SqlUtil.longOf(body.get("categoryId"));
        for (int i = 0; i < ids.size(); i++) {
            Map<String, Object> row = loadDish(ids.get(i));
            assertWritable(row);
            if (categoryId > 0 && SqlUtil.longOf(row.get("category_id")) != categoryId) {
                throw new BizException("仅支持同一分类内排序");
            }
            jdbc.update("UPDATE prod_dish SET sort = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                    i + 1, ids.get(i), Ctx.tenantId());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("savedCount", ids.size());
        return out;
    }

    public Map<String, Object> batchPrice(Map<String, Object> body) {
        List<Long> ids = resolveIds(body);
        if (ids.isEmpty()) throw new BizException("请先勾选要改价的菜品");
        String mode = SqlUtil.str(body.get("mode"));
        if (mode.isEmpty()) mode = "fixed";
        boolean percent = "percent".equals(mode);
        BigDecimal rate = SqlUtil.dec(body.get("percent"), BigDecimal.ZERO);
        if (percent && (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0)) throw new BizException("请填写正确的调整比例");
        boolean up = !"down".equals(SqlUtil.str(body.get("direction")));
        boolean preview = Boolean.TRUE.equals(body.get("preview")) || "1".equals(SqlUtil.str(body.get("preview")));
        List<Map<String, Object>> changes = new ArrayList<>();
        for (Long id : ids) {
            Map<String, Object> row;
            try {
                row = loadDish(id);
                assertWritable(row);
            } catch (BizException e) {
                continue;
            }
            Map<String, Object> change = new LinkedHashMap<>();
            change.put("id", id);
            change.put("dishName", row.get("dish_name"));
            Map<String, Object> before = new LinkedHashMap<>();
            Map<String, Object> after = new LinkedHashMap<>();
            String[][] priceFields = {
                    {"salePrice", "sale_price"}, {"memberPrice1", "member_price"},
                    {"memberPrice2", "member_price2"}, {"memberPrice3", "member_price3"}
            };
            for (String[] pf : priceFields) {
                BigDecimal old = dec(row.get(pf[1]));
                BigDecimal next;
                if (percent) {
                    BigDecimal factor = rate.divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP);
                    next = up ? old.multiply(BigDecimal.ONE.add(factor)) : old.multiply(BigDecimal.ONE.subtract(factor));
                    next = next.setScale(2, RoundingMode.HALF_UP);
                    if (next.compareTo(BigDecimal.ZERO) < 0) next = BigDecimal.ZERO;
                } else {
                    next = money(body.get(pf[0]), null);
                }
                if (next == null) continue;
                before.put(pf[0], old);
                after.put(pf[0], next);
            }
            if (after.isEmpty()) continue;
            change.put("before", before);
            change.put("after", after);
            changes.add(change);
            if (!preview) {
                boolean storePriceOnly = storeScoped() && SqlUtil.longOf(row.get("store_id")) == 0;
                if (storePriceOnly) {
                    upsertStoreDish(id, requireStore(),
                            (BigDecimal) after.getOrDefault("salePrice", dec(row.get("sale_price"))),
                            (BigDecimal) after.getOrDefault("memberPrice1", dec(row.get("member_price"))),
                            (BigDecimal) after.getOrDefault("memberPrice2", dec(row.get("member_price2"))),
                            (BigDecimal) after.getOrDefault("memberPrice3", dec(row.get("member_price3"))),
                            SqlUtil.intOf(row.get("status"), 1));
                } else {
                    jdbc.update("""
                            UPDATE prod_dish SET sale_price = ?, member_price = ?, member_price2 = ?, member_price3 = ?,
                                updated_at = CURRENT_TIMESTAMP
                            WHERE id = ? AND tenant_id = ?
                            """, after.getOrDefault("salePrice", row.get("sale_price")),
                            after.getOrDefault("memberPrice1", row.get("member_price")),
                            after.getOrDefault("memberPrice2", row.get("member_price2")),
                            after.getOrDefault("memberPrice3", row.get("member_price3")),
                            id, Ctx.tenantId());
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("preview", preview);
        out.put("count", changes.size());
        out.put("changes", changes);
        return out;
    }

    // ==================== 导入 / 导出 ====================

    public byte[] template() {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("菜品资料");
            CellStyle head = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            head.setFont(font);
            String[] heads = {"菜品编码*", "菜品名称*", "菜品分类*", "菜品单位*", "菜品售价*", "会员价1",
                    "会员价2", "会员价3", "成本", "起售份数", "增量售卖数", "状态"};
            Row h = sheet.createRow(0);
            for (int i = 0; i < heads.length; i++) {
                Cell c = h.createCell(i);
                c.setCellValue(heads[i]);
                c.setCellStyle(head);
                sheet.setColumnWidth(i, 18 * 256);
            }
            Sheet note = wb.createSheet("填写说明");
            String[] notes = {
                    "1. 菜品编码、名称、分类、单位、售价为必填项；编码在门店内唯一，重复行会被跳过。",
                    "2. 菜品分类需与「菜品分类」中已存在的分类名称一致，不存在则跳过。",
                    "3. 菜品单位可填常用单位或自定义单位，如：份、斤、杯。",
                    "4. 售价、会员价、成本需为非负数字；会员价留空按 0 处理。",
                    "5. 起售份数、增量售卖数默认为 1，支持 0.5 倍数。",
                    "6. 状态可填「启用」或「停用」，留空默认启用。",
                    "7. 单次最多导入 500 条，文件不超过 5MB，仅支持 .xls/.xlsx。",
                    "8. 拼音码由系统根据名称自动生成，导出后可用于检索。"
            };
            for (int i = 0; i < notes.length; i++) note.createRow(i).createCell(0).setCellValue(notes[i]);
            note.setColumnWidth(0, 90 * 256);
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BizException("导入模板生成失败，请稍后重试");
        }
    }

    @Transactional
    public Map<String, Object> importFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BizException("请先选择导入文件");
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!filename.endsWith(".xls") && !filename.endsWith(".xlsx")) throw new BizException("请上传 .xls 或 .xlsx 文件");
        if (file.getSize() > MAX_IMPORT_SIZE) throw new BizException("文件大小不能超过 5MB");
        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        long storeId = storeScoped() ? requireStore() : 0L;
        try (InputStream in = file.getInputStream(); Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getNumberOfSheets() > 0 ? wb.getSheetAt(0) : null;
            if (sheet == null) throw new BizException("导入文件没有可读取的数据");
            int lastRow = sheet.getLastRowNum();
            if (lastRow < 1) throw new BizException("导入文件没有数据行，请先下载模板填写");
            if (lastRow > MAX_IMPORT_ROWS) throw new BizException("单次导入最多 500 条，请分批导入");
            for (int r = 1; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String code = text(formatter, row, 0);
                String name = text(formatter, row, 1);
                if (code.isEmpty() && name.isEmpty()) continue;
                try {
                    Map<String, Object> body = new LinkedHashMap<>();
                    body.put("dishCode", code);
                    body.put("dishName", name);
                    String categoryName = text(formatter, row, 2);
                    body.put("categoryId", categoryIdByName(categoryName));
                    body.put("unitName", text(formatter, row, 3));
                    body.put("salePrice", text(formatter, row, 4));
                    body.put("memberPrice1", text(formatter, row, 5));
                    body.put("memberPrice2", text(formatter, row, 6));
                    body.put("memberPrice3", text(formatter, row, 7));
                    body.put("costPrice", text(formatter, row, 8));
                    body.put("minQty", text(formatter, row, 9));
                    body.put("stepQty", text(formatter, row, 10));
                    body.put("status", parseStatus(text(formatter, row, 11)));
                    body.put("storeId", storeId);
                    create(body);
                    success++;
                } catch (BizException e) {
                    failures.add(importFail(r + 1, code, name, e.getMessage()));
                }
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("文件格式或大小不符合要求，请下载模板后重新填写");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", success);
        out.put("failCount", failures.size());
        out.put("failures", failures);
        return out;
    }

    public byte[] export(Map<String, Object> q) {
        q.put("page", 1);
        q.put("size", 200);
        q.put("status", q.get("status") == null ? -1 : q.get("status"));
        List<Map<String, Object>> all = new ArrayList<>();
        int page = 1;
        while (true) {
            q.put("page", page);
            Map<String, Object> result = list(q);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> records = (List<Map<String, Object>>) result.get("records");
            all.addAll(records);
            long total = SqlUtil.longOf(result.get("total"));
            if (all.size() >= total || records.isEmpty() || page > 100) break;
            page++;
        }
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("菜品资料");
            CellStyle head = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            head.setFont(font);
            String[] heads = {"菜品编码", "菜品名称", "拼音码", "菜品分类", "单位", "菜品类型", "售价", "会员价1",
                    "会员价2", "会员价3", "成本", "起售份数", "增量售卖数", "规格", "描述", "状态", "所属门店",
                    "收银POS", "扫码点餐", "平板端", "员工端",
                    "可折扣", "厨打标记", "打印标签", "积分", "计低消", "可赠送", "时价菜", "计库存",
                    "扫码限堂食", "推荐菜", "称重菜", "直销商品", "收服务费", "一菜多吃", "赠金结账"};
            Row h = sheet.createRow(0);
            for (int i = 0; i < heads.length; i++) {
                Cell c = h.createCell(i);
                c.setCellValue(heads[i]);
                c.setCellStyle(head);
                sheet.setColumnWidth(i, 16 * 256);
            }
            int r = 1;
            for (Map<String, Object> d : all) {
                Row row = sheet.createRow(r++);
                int c = 0;
                row.createCell(c++).setCellValue(SqlUtil.str(d.get("dishCode")));
                row.createCell(c++).setCellValue(SqlUtil.str(d.get("dishName")));
                row.createCell(c++).setCellValue(SqlUtil.str(d.get("pinyinCode")));
                row.createCell(c++).setCellValue(SqlUtil.str(d.get("categoryName")));
                row.createCell(c++).setCellValue(SqlUtil.str(d.get("unitName")));
                row.createCell(c++).setCellValue(dishTypeName(SqlUtil.intOf(d.get("dishType"), 1)));
                row.createCell(c++).setCellValue(num(d.get("salePrice")));
                row.createCell(c++).setCellValue(num(d.get("memberPrice")));
                row.createCell(c++).setCellValue(num(d.get("memberPrice2")));
                row.createCell(c++).setCellValue(num(d.get("memberPrice3")));
                row.createCell(c++).setCellValue(num(d.get("costPrice")));
                row.createCell(c++).setCellValue(num(d.get("minQty")));
                row.createCell(c++).setCellValue(num(d.get("stepQty")));
                row.createCell(c++).setCellValue(SqlUtil.str(d.get("specSummary")));
                row.createCell(c++).setCellValue(SqlUtil.str(d.get("description")));
                row.createCell(c++).setCellValue(SqlUtil.intOf(d.get("status"), 1) == 1 ? "启用" : "停用");
                row.createCell(c++).setCellValue(SqlUtil.str(d.get("storeName")));
                for (String key : CHANNELS.keySet()) {
                    row.createCell(c++).setCellValue(Boolean.TRUE.equals(d.get(key)) ? "是" : "否");
                }
                for (String key : ATTR_LABELS.keySet()) {
                    row.createCell(c++).setCellValue(Boolean.TRUE.equals(d.get(key)) ? "是" : "否");
                }
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BizException("导出失败，请稍后重试");
        }
    }

    // ==================== 图片 ====================

    public Map<String, Object> uploadImage(MultipartFile file, String type) {
        if (file == null || file.isEmpty()) throw new BizException("请先选择图片");
        String ext = extOf(file.getOriginalFilename());
        assertImage(ext, file.getSize());
        String name = "dish-" + idGen.next() + "." + ext;
        try {
            Path dir = uploadRoot.resolve("dish");
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(name));
        } catch (Exception e) {
            throw new BizException("图片保存失败，请稍后重试");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("url", "/api/files/dish/" + name);
        out.put("type", type == null || type.isBlank() ? "dish" : type);
        return out;
    }

    @Transactional
    public Map<String, Object> importImages(MultipartFile file, String type) {
        if (file == null || file.isEmpty()) throw new BizException("请先选择图片压缩包");
        boolean banner = "banner".equals(type);
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (file.getSize() > MAX_ZIP_SIZE) throw new BizException("压缩包不能超过 50MB");
        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        if (filename.endsWith(".zip")) {
            try (ZipInputStream zin = new ZipInputStream(file.getInputStream())) {
                ZipEntry entry;
                while ((entry = zin.getNextEntry()) != null) {
                    if (entry.isDirectory()) continue;
                    String entryName = entry.getName();
                    String ext = extOf(entryName);
                    byte[] data = zin.readAllBytes();
                    try {
                        assertImage(ext, data.length);
                        String base = entryName.substring(entryName.lastIndexOf('/') + 1);
                        String code = base.substring(0, base.lastIndexOf('.')).trim();
                        long dishId = findDishIdByCode(code);
                        if (dishId <= 0) throw new BizException("未匹配到菜品编码「" + code + "」");
                        String saved = saveImageBytes(data, ext, code + (banner ? "-banner" : ""));
                        jdbc.update("UPDATE prod_dish SET " + (banner ? "banner_image_url" : "image_url")
                                + " = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                                "/api/files/dish/" + saved, dishId, Ctx.tenantId());
                        success++;
                    } catch (BizException e) {
                        failures.add(imageFail(entryName, e.getMessage()));
                    }
                }
            } catch (Exception e) {
                throw new BizException("压缩包解析失败，请确认文件格式");
            }
        } else {
            String ext = extOf(filename);
            try {
                assertImage(ext, file.getSize());
                String base = filename.substring(0, filename.lastIndexOf('.')).trim();
                long dishId = findDishIdByCode(base);
                if (dishId <= 0) throw new BizException("未匹配到菜品编码「" + base + "」");
                String saved = saveImageBytes(file.getBytes(), ext, base + (banner ? "-banner" : ""));
                jdbc.update("UPDATE prod_dish SET " + (banner ? "banner_image_url" : "image_url")
                        + " = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                        "/api/files/dish/" + saved, dishId, Ctx.tenantId());
                success++;
            } catch (BizException e) {
                failures.add(imageFail(filename, e.getMessage()));
            } catch (Exception e) {
                throw new BizException("图片读取失败，请稍后重试");
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", success);
        out.put("failCount", failures.size());
        out.put("failures", failures);
        return out;
    }

    private String saveImageBytes(byte[] data, String ext, String base) {
        String safe = base.replaceAll("[^A-Za-z0-9\\u4e00-\\u9fa5_-]", "_");
        String name = safe + "-" + (System.currentTimeMillis() % 100000) + "." + ext;
        try {
            Path dir = uploadRoot.resolve("dish");
            Files.createDirectories(dir);
            Files.write(dir.resolve(name), data);
            return name;
        } catch (Exception e) {
            throw new BizException("图片保存失败，请稍后重试");
        }
    }

    // ==================== 内部方法 ====================

    private long insertDish(Map<String, Object> body, long storeId, Long id) {
        String code = checkCode(body.get("dishCode"));
        String name = checkName(body.get("dishName"));
        long categoryId = SqlUtil.longOf(body.get("categoryId"));
        if (categoryId <= 0) throw new BizException("请选择菜品分类");
        if (categoryName(categoryId).isEmpty()) throw new BizException("菜品分类不存在，请重新选择");
        String unitName = SqlUtil.str(body.get("unitName"));
        long unitId = SqlUtil.longOf(body.get("unitId"));
        if (unitName.isEmpty() && unitId > 0) unitName = unitNameById(unitId);
        if (unitName.isEmpty()) throw new BizException("请填写菜品单位");
        if (unitName.length() > 10) throw new BizException("菜品单位不能超过 10 个字");

        boolean marketPrice = boolOf(body.get("marketPrice"));
        BigDecimal salePrice = money(body.get("salePrice"), BigDecimal.ZERO);
        if (salePrice == null) salePrice = BigDecimal.ZERO;
        if (!marketPrice && body.get("salePrice") != null && SqlUtil.str(body.get("salePrice")).isEmpty()) {
            throw new BizException("请填写菜品售价");
        }
        BigDecimal member1 = money(body.get("memberPrice1"), BigDecimal.ZERO);
        BigDecimal member2 = money(body.get("memberPrice2"), BigDecimal.ZERO);
        BigDecimal member3 = money(body.get("memberPrice3"), BigDecimal.ZERO);
        BigDecimal cost = money(body.get("costPrice"), BigDecimal.ZERO);
        BigDecimal minQty = qty(body.get("minQty"), BigDecimal.ONE, "起售份数");
        BigDecimal stepQty = qty(body.get("stepQty"), BigDecimal.ONE, "增量售卖数");
        if (stepQty.compareTo(BigDecimal.ZERO) <= 0) throw new BizException("增量售卖数需大于 0");
        if (minQty.compareTo(stepQty) < 0 && minQty.compareTo(BigDecimal.ZERO) > 0) {
            // 起售份数允许小于单步步长（如 0.5 斤起售、1 斤步长），仅做非负校验
        }
        int orderLimit = SqlUtil.intOf(body.get("orderLimitQty"), 0);
        if (orderLimit < 0) throw new BizException("每单限点需为正整数");

        String pinyin = SqlUtil.str(body.get("pinyinCode"));
        if (pinyin.isEmpty()) pinyin = PinyinUtil.initials(name);
        if (pinyin.length() > 20) throw new BizException("拼音码不能超过 20 位");

        String description = SqlUtil.str(body.get("description"));
        if (description.length() > 20) throw new BizException("菜品描述不能超过 20 个字");

        int dishType = SqlUtil.intOf(body.get("dishType"), 1);
        if (dishType < 1 || dishType > 4) dishType = 1;

        // 显示端至少一个
        Integer[] channels = new Integer[4];
        String[] channelKeys = {"channelPos", "channelScan", "channelPad", "channelStaff"};
        boolean anyChannel = false;
        for (int i = 0; i < channelKeys.length; i++) {
            Object v = body.get(channelKeys[i]);
            channels[i] = v == null ? 1 : (boolOf(v) ? 1 : 0);
            if (channels[i] == 1) anyChannel = true;
        }
        if (!anyChannel) throw new BizException("至少选择一个显示端");

        int status = body.get("status") == null ? 1 : (SqlUtil.intOf(body.get("status"), 1) == 1 ? 1 : 0);
        int sort = SqlUtil.intOf(body.get("sortNo"), 0);
        String remark = SqlUtil.str(body.get("remark"));
        String barcode = SqlUtil.str(body.get("barcode"));
        String kitchenType = SqlUtil.str(body.get("kitchenType"));
        int saleDateType = SqlUtil.intOf(body.get("saleDateType"), 0);
        Object saleStart = timestamp(body.get("saleStart"));
        Object saleEnd = timestamp(body.get("saleEnd"));
        if (saleDateType == 1) {
            if (saleStart == null || saleEnd == null) throw new BizException("请填写售卖起止时间");
        } else {
            saleStart = null;
            saleEnd = null;
        }

        List<String> columns = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        columns.add("tenant_id");
        args.add(Ctx.tenantId());
        columns.add("store_id");
        args.add(storeId);
        columns.add("category_id");
        args.add(categoryId);
        columns.add("dish_code");
        args.add(code);
        columns.add("dish_name");
        args.add(name);
        columns.add("pinyin_code");
        args.add(pinyin);
        columns.add("dish_type");
        args.add(dishType);
        columns.add("sale_price");
        args.add(salePrice);
        columns.add("member_price");
        args.add(member1);
        columns.add("member_price2");
        args.add(member2);
        columns.add("member_price3");
        args.add(member3);
        columns.add("cost_price");
        args.add(cost);
        columns.add("unit_id");
        args.add(unitId);
        columns.add("unit_name");
        args.add(unitName);
        columns.add("barcode");
        args.add(barcode);
        columns.add("description");
        args.add(description);
        columns.add("min_qty");
        args.add(minQty);
        columns.add("step_qty");
        args.add(stepQty);
        columns.add("order_limit_qty");
        args.add(orderLimit);
        columns.add("commission_type");
        args.add(SqlUtil.intOf(body.get("commissionType"), 0));
        columns.add("commission_value");
        args.add(money(body.get("commissionValue"), BigDecimal.ZERO));
        columns.add("plan_id");
        args.add(SqlUtil.longOf(body.get("planId")));
        columns.add("pack_fee_type");
        args.add(SqlUtil.intOf(body.get("packFeeType"), 1));
        columns.add("finance_category");
        args.add(SqlUtil.str(body.get("financeCategory")));
        columns.add("image_url");
        args.add(SqlUtil.str(body.get("imageUrl")));
        columns.add("banner_image_url");
        args.add(SqlUtil.str(body.get("bannerImageUrl")));
        for (int i = 0; i < channelKeys.length; i++) {
            columns.add(CHANNELS.get(channelKeys[i]));
            args.add(channels[i]);
        }
        for (Map.Entry<String, String> e : ATTRS.entrySet()) {
            columns.add(e.getValue());
            args.add(boolOf(body.get(e.getKey())) ? 1 : 0);
        }
        columns.add("sale_date_type");
        args.add(saleDateType);
        columns.add("sale_start");
        args.add(saleStart);
        columns.add("sale_end");
        args.add(saleEnd);
        columns.add("kitchen_type");
        args.add(kitchenType);
        columns.add("sort");
        args.add(sort);
        columns.add("remark");
        args.add(remark);
        columns.add("status");
        args.add(status);
        columns.add("updated_at");
        args.add(java.sql.Timestamp.valueOf(LocalDateTime.now()));
        if (id == null) {
            long newId = idGen.next();
            columns.add(0, "id");
            args.add(0, newId);
            columns.add("created_at");
            args.add(java.sql.Timestamp.valueOf(LocalDateTime.now()));
            jdbc.update("INSERT INTO prod_dish (" + String.join(",", columns) + ", deleted_flag) VALUES ("
                    + placeholders(columns.size()) + ", 0)", args.toArray());
            return newId;
        } else {
            List<String> sets = new ArrayList<>();
            List<Object> setArgs = new ArrayList<>();
            for (int i = 0; i < columns.size(); i++) {
                if ("tenant_id".equals(columns.get(i)) || "store_id".equals(columns.get(i))) continue;
                sets.add(columns.get(i) + " = ?");
                setArgs.add(args.get(i));
            }
            setArgs.add(id);
            setArgs.add(Ctx.tenantId());
            jdbc.update("UPDATE prod_dish SET " + String.join(", ", sets) + " WHERE id = ? AND tenant_id = ?",
                    setArgs.toArray());
            return id;
        }
    }

    private void savePractices(long dishId, Object raw) {
        jdbc.update("""
                DELETE FROM prod_dish_practice_item WHERE tenant_id = ? AND group_id IN
                (SELECT id FROM prod_dish_practice_group WHERE tenant_id = ? AND dish_id = ?)
                """, Ctx.tenantId(), Ctx.tenantId(), dishId);
        jdbc.update("DELETE FROM prod_dish_practice_group WHERE tenant_id = ? AND dish_id = ?", Ctx.tenantId(), dishId);
        if (!(raw instanceof List<?> groups) || groups.isEmpty()) return;
        int gSort = 1;
        for (Object go : groups) {
            if (!(go instanceof Map<?, ?> g)) continue;
            String groupName = SqlUtil.str(g.get("groupName"));
            if (groupName.isEmpty()) groupName = "做法组 " + gSort;
            if (groupName.length() > 20) throw new BizException("做法组名称不能超过 20 个字");
            boolean required = boolOf(g.get("required"));
            int maxSelect = SqlUtil.intOf(g.get("maxSelect"), 0);
            if (boolOf(g.get("maxLimit")) && maxSelect <= 0) throw new BizException("请填写「" + groupName + "」的最多可选数");
            if (!boolOf(g.get("maxLimit"))) maxSelect = 0;
            List<?> items = g.get("items") instanceof List<?> list ? list : List.of();
            if (required && items.isEmpty()) throw new BizException("该做法组设为必选，请至少添加一个做法");
            long groupId = idGen.next();
            jdbc.update("""
                    INSERT INTO prod_dish_practice_group (id, tenant_id, dish_id, group_name, required_flag, max_select, sort, created_at)
                    VALUES (?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                    """, groupId, Ctx.tenantId(), dishId, groupName, required ? 1 : 0, maxSelect, gSort++);
            int iSort = 1;
            Set<String> seen = new HashSet<>();
            boolean defaultUsed = false;
            for (Object io : items) {
                if (!(io instanceof Map<?, ?> item)) continue;
                String pname = SqlUtil.str(item.get("practiceName"));
                if (pname.isEmpty()) continue;
                if (!seen.add(pname)) continue;
                int addType = SqlUtil.intOf(item.get("addType"), 0);
                BigDecimal addAmount = money(item.get("addAmount"), BigDecimal.ZERO);
                if (addType == 0) addAmount = BigDecimal.ZERO;
                boolean isDefault = boolOf(item.get("isDefault"));
                if (isDefault && defaultUsed) throw new BizException("同组内默认推荐只能有一个");
                if (isDefault) defaultUsed = true;
                jdbc.update("""
                        INSERT INTO prod_dish_practice_item (id, tenant_id, group_id, practice_id, practice_name,
                            add_type, add_amount, is_default, sort, created_at)
                        VALUES (?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                        """, idGen.next(), Ctx.tenantId(), groupId, SqlUtil.longOf(item.get("practiceId")),
                        pname, addType, addAmount, isDefault ? 1 : 0, iSort++);
            }
        }
    }

    private void saveSpecs(long dishId, Object raw) {
        jdbc.update("DELETE FROM prod_dish_spec WHERE tenant_id = ? AND dish_id = ?", Ctx.tenantId(), dishId);
        if (!(raw instanceof List<?> rows) || rows.isEmpty()) return;
        int sort = 1;
        int defaults = 0;
        List<Object[]> batch = new ArrayList<>();
        Map<String, Long> specIdByName = specIdsByName();
        for (Object ro : rows) {
            if (!(ro instanceof Map<?, ?> row)) continue;
            String specName = SqlUtil.str(row.get("specName"));
            if (specName.isEmpty()) continue;
            BigDecimal price = money(row.get("price"), null);
            if (price == null) throw new BizException("请填写「" + specName + "」的单价");
            BigDecimal defaultQty = SqlUtil.dec(row.get("defaultQty"), BigDecimal.ZERO);
            if (defaultQty == null || defaultQty.compareTo(BigDecimal.ZERO) < 0) defaultQty = BigDecimal.ZERO;
            if (defaultQty.compareTo(BigDecimal.ZERO) > 0) defaults++;
            long specId = SqlUtil.longOf(row.get("specId"));
            if (specId <= 0) specId = specIdByName.getOrDefault(specName, 0L);
            batch.add(new Object[]{idGen.next(), Ctx.tenantId(), dishId, specId,
                    specName, defaultQty, price, money(row.get("memberPrice1"), BigDecimal.ZERO),
                    money(row.get("memberPrice2"), BigDecimal.ZERO), money(row.get("memberPrice3"), BigDecimal.ZERO),
                    SqlUtil.intOf(row.get("status"), 1) == 1 ? 1 : 0, sort++});
        }
        if (defaults > 1) throw new BizException("默认规格只能有一个");
        for (Object[] b : batch) {
            jdbc.update("""
                    INSERT INTO prod_dish_spec (id, tenant_id, dish_id, spec_id, spec_name, default_qty, price,
                        member_price1, member_price2, member_price3, status, sort, created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                    """, b);
        }
    }

    /** 规格名称 → 规格字典 ID，供菜品多规格回填 spec_id（含停用项，保证历史配置可追溯） */
    private Map<String, Long> specIdsByName() {
        Map<String, Long> map = new LinkedHashMap<>();
        String sql = """
                SELECT id, spec_name FROM prod_spec_dict
                WHERE tenant_id = ? AND deleted_flag = 0 AND store_id IN (0, ?)
                ORDER BY store_id DESC, id
                """;
        long storeId = Ctx.currentStoreId();
        for (Map<String, Object> r : jdbc.queryForList(sql, Ctx.tenantId(), Math.max(storeId, 0))) {
            map.putIfAbsent(SqlUtil.str(r.get("spec_name")), SqlUtil.longOf(r.get("id")));
        }
        return map;
    }

    private List<Map<String, Object>> practiceGroups(long dishId) {
        List<Map<String, Object>> groups = jdbc.queryForList("""
                SELECT id, group_name, required_flag, max_select FROM prod_dish_practice_group
                WHERE tenant_id = ? AND dish_id = ? ORDER BY sort, id
                """, Ctx.tenantId(), dishId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> g : groups) {
            long gid = SqlUtil.longOf(g.get("id"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(gid));
            m.put("groupName", g.get("group_name"));
            m.put("required", SqlUtil.intOf(g.get("required_flag"), 0) == 1);
            m.put("maxSelect", SqlUtil.intOf(g.get("max_select"), 0));
            m.put("maxLimit", SqlUtil.intOf(g.get("max_select"), 0) > 0);
            List<Map<String, Object>> items = jdbc.queryForList("""
                    SELECT id, practice_id, practice_name, add_type, add_amount, is_default FROM prod_dish_practice_item
                    WHERE tenant_id = ? AND group_id = ? ORDER BY sort, id
                    """, Ctx.tenantId(), gid);
            List<Map<String, Object>> itemViews = new ArrayList<>();
            for (Map<String, Object> it : items) {
                Map<String, Object> im = new LinkedHashMap<>();
                im.put("id", String.valueOf(SqlUtil.longOf(it.get("id"))));
                im.put("practiceId", SqlUtil.longOf(it.get("practice_id")));
                im.put("practiceName", it.get("practice_name"));
                im.put("addType", SqlUtil.intOf(it.get("add_type"), 0));
                im.put("addAmount", it.get("add_amount"));
                im.put("isDefault", SqlUtil.intOf(it.get("is_default"), 0) == 1);
                itemViews.add(im);
            }
            m.put("items", itemViews);
            out.add(m);
        }
        return out;
    }

    private List<Map<String, Object>> specs(long dishId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, spec_id, spec_name, default_qty, price, member_price1, member_price2, member_price3, status
                FROM prod_dish_spec WHERE tenant_id = ? AND dish_id = ? ORDER BY sort, id
                """, Ctx.tenantId(), dishId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("specId", SqlUtil.longOf(r.get("spec_id")));
            m.put("specName", r.get("spec_name"));
            m.put("defaultQty", r.get("default_qty"));
            m.put("price", r.get("price"));
            m.put("memberPrice1", r.get("member_price1"));
            m.put("memberPrice2", r.get("member_price2"));
            m.put("memberPrice3", r.get("member_price3"));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            out.add(m);
        }
        return out;
    }

    private Map<Long, String> specSummary(List<Long> dishIds) {
        Map<Long, String> out = new HashMap<>();
        if (dishIds.isEmpty()) return out;
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT dish_id, spec_name FROM prod_dish_spec
                WHERE tenant_id = ? AND dish_id IN (""" + placeholders(dishIds.size()) + ") ORDER BY sort, id",
                merge(Ctx.tenantId(), dishIds));
        for (Map<String, Object> r : rows) {
            long id = SqlUtil.longOf(r.get("dish_id"));
            out.merge(id, SqlUtil.str(r.get("spec_name")), (a, b) -> a + "/" + b);
        }
        return out;
    }

    private void syncStoreRows(long dishId, long storeId, Map<String, Object> oldRow) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT sale_price, member_price, member_price2, member_price3, status FROM prod_dish
                WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, dishId, Ctx.tenantId());
        if (rows.isEmpty()) return;
        Map<String, Object> d = rows.get(0);
        List<Map<String, Object>> stores = new ArrayList<>();
        if (storeId > 0) {
            stores.add(Map.of("id", storeId));
        } else {
            stores = jdbc.queryForList("SELECT id FROM sys_store WHERE tenant_id = ? AND status = 1 AND deleted_flag = 0",
                    Ctx.tenantId());
        }
        BigDecimal oldSale = oldRow == null ? null : dec(oldRow.get("sale_price"));
        BigDecimal oldMember = oldRow == null ? null : dec(oldRow.get("member_price"));
        for (Map<String, Object> s : stores) {
            long sid = SqlUtil.longOf(s.get("id"));
            List<Map<String, Object>> exists = jdbc.queryForList("""
                    SELECT id, sale_price, member_price FROM prod_store_dish
                    WHERE tenant_id = ? AND store_id = ? AND dish_id = ?
                    """, Ctx.tenantId(), sid, dishId);
            if (exists.isEmpty()) {
                jdbc.update("""
                        INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_price, member_price,
                            member_price2, member_price3, sale_status, sold_out, created_at, updated_at)
                        VALUES (?,?,?,?,?,?,?,?,?,0,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                        """, idGen.next(), Ctx.tenantId(), sid, dishId, dec(d.get("sale_price")),
                        dec(d.get("member_price")), dec(d.get("member_price2")), dec(d.get("member_price3")),
                        SqlUtil.intOf(d.get("status"), 1));
                continue;
            }
            Map<String, Object> cur = exists.get(0);
            BigDecimal curSale = dec(cur.get("sale_price"));
            BigDecimal curMember = dec(cur.get("member_price"));
            // 总部改价时，仅同步仍使用总部原价的门店；门店自定义价格保留
            boolean untouched = oldSale == null
                    || (curSale.compareTo(oldSale) == 0 && curMember.compareTo(oldMember) == 0);
            if (untouched) {
                jdbc.update("""
                        UPDATE prod_store_dish SET sale_price = ?, member_price = ?, member_price2 = ?, member_price3 = ?,
                            updated_at = CURRENT_TIMESTAMP
                        WHERE tenant_id = ? AND store_id = ? AND dish_id = ?
                        """, dec(d.get("sale_price")), dec(d.get("member_price")), dec(d.get("member_price2")),
                        dec(d.get("member_price3")), Ctx.tenantId(), sid, dishId);
            }
        }
    }

    private void upsertStoreDish(long dishId, long storeId, BigDecimal sale, BigDecimal m1,
                                 BigDecimal m2, BigDecimal m3, int status) {
        List<Map<String, Object>> exists = jdbc.queryForList("""
                SELECT id FROM prod_store_dish WHERE tenant_id = ? AND store_id = ? AND dish_id = ?
                """, Ctx.tenantId(), storeId, dishId);
        if (exists.isEmpty()) {
            jdbc.update("""
                    INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_price, member_price,
                        member_price2, member_price3, sale_status, sold_out, created_at, updated_at)
                    VALUES (?,?,?,?,?,?,?,?,?,0,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, idGen.next(), Ctx.tenantId(), storeId, dishId, sale, m1, m2, m3, status);
        } else {
            jdbc.update("""
                    UPDATE prod_store_dish SET sale_price = ?, member_price = ?, member_price2 = ?, member_price3 = ?,
                        sale_status = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE tenant_id = ? AND store_id = ? AND dish_id = ?
                    """, sale, m1, m2, m3, status, Ctx.tenantId(), storeId, dishId);
        }
    }

    private void removeChildren(long dishId) {
        jdbc.update("""
                DELETE FROM prod_dish_practice_item WHERE tenant_id = ? AND group_id IN
                (SELECT id FROM prod_dish_practice_group WHERE tenant_id = ? AND dish_id = ?)
                """, Ctx.tenantId(), Ctx.tenantId(), dishId);
        jdbc.update("DELETE FROM prod_dish_practice_group WHERE tenant_id = ? AND dish_id = ?", Ctx.tenantId(), dishId);
        jdbc.update("DELETE FROM prod_dish_spec WHERE tenant_id = ? AND dish_id = ?", Ctx.tenantId(), dishId);
    }

    private Map<String, Object> loadDish(long id) {
        String sql = "SELECT * FROM prod_dish WHERE id = ? AND tenant_id = ? AND deleted_flag = 0";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("菜品不存在或已删除");
        Map<String, Object> row = rows.get(0);
        if (storeScoped()) {
            long storeId = requireStore();
            long dishStore = SqlUtil.longOf(row.get("store_id"));
            if (dishStore > 0 && dishStore != storeId) throw new BizException("无权查看其他门店的菜品");
        }
        return row;
    }

    private void assertWritable(Map<String, Object> row) {
        if (storeScoped()) {
            long storeId = requireStore();
            long dishStore = SqlUtil.longOf(row.get("store_id"));
            if (dishStore > 0 && dishStore != storeId) throw new BizException("无权修改其他门店的菜品");
            if (SqlUtil.intOf(row.get("hq_locked"), 0) == 1) throw new BizException("总部已锁定该菜品，门店仅可查看");
        }
    }

    private long countOrderItems(long dishId) {
        Long n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM trade_order_item WHERE tenant_id = ? AND dish_id = ?
                """, Long.class, Ctx.tenantId(), dishId);
        return n == null ? 0 : n;
    }

    private List<Long> resolveIds(Map<String, Object> body) {
        String mode = SqlUtil.str(body.get("mode"));
        List<Long> ids = new ArrayList<>();
        if ("category".equals(mode)) {
            long categoryId = SqlUtil.longOf(body.get("categoryId"));
            if (categoryId <= 0) throw new BizException("请选择要编辑的分类");
            Set<Long> categoryIds = categoryWithChildren(categoryId);
            if (categoryIds.isEmpty()) throw new BizException("分类不存在或已删除");
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    SELECT id FROM prod_dish WHERE tenant_id = ? AND deleted_flag = 0 AND category_id IN ("""
                    + placeholders(categoryIds.size()) + ")",
                    merge(Ctx.tenantId(), new ArrayList<>(categoryIds)));
            for (Map<String, Object> r : rows) ids.add(SqlUtil.longOf(r.get("id")));
        } else if (body.get("ids") instanceof List<?> list) {
            for (Object o : list) {
                long id = SqlUtil.longOf(o);
                if (id > 0 && !ids.contains(id)) ids.add(id);
            }
        }
        if (storeScoped()) {
            long storeId = requireStore();
            ids.removeIf(id -> {
                try {
                    long dishStore = SqlUtil.longOf(loadDish(id).get("store_id"));
                    return dishStore > 0 && dishStore != storeId;
                } catch (BizException e) {
                    return true;
                }
            });
        }
        return ids;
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
        Set<Long> out = new HashSet<>();
        collect(categoryId, children, out);
        return out;
    }

    private void collect(long id, Map<Long, List<Long>> children, Set<Long> out) {
        if (!out.add(id)) return;
        for (Long child : children.getOrDefault(id, List.of())) collect(child, children, out);
    }

    private String categoryName(long id) {
        if (id <= 0) return "";
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT category_name FROM prod_category WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        return rows.isEmpty() ? "" : SqlUtil.str(rows.get(0).get("category_name"));
    }

    private long categoryIdByName(String name) {
        if (name == null || name.isBlank()) throw new BizException("菜品分类不能为空");
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id FROM prod_category WHERE tenant_id = ? AND category_name = ? AND deleted_flag = 0
                ORDER BY category_level, id LIMIT 1
                """, Ctx.tenantId(), name.trim());
        if (rows.isEmpty()) throw new BizException("菜品分类「" + name + "」不存在");
        return SqlUtil.longOf(rows.get(0).get("id"));
    }

    private String storeName(long id) {
        if (id <= 0) return "";
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT store_name FROM sys_store WHERE id = ?", id);
        return rows.isEmpty() ? "" : SqlUtil.str(rows.get(0).get("store_name"));
    }

    private String unitNameById(long id) {
        if (id <= 0) return "";
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT unit_name FROM prod_unit WHERE id = ? AND tenant_id = ?
                """, id, Ctx.tenantId());
        return rows.isEmpty() ? "" : SqlUtil.str(rows.get(0).get("unit_name"));
    }

    private long findDishIdByCode(String code) {
        if (code == null || code.isBlank()) return 0;
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id FROM prod_dish WHERE tenant_id = ? AND UPPER(dish_code) = ? AND deleted_flag = 0
                ORDER BY store_id DESC LIMIT 1
                """, Ctx.tenantId(), code.trim().toUpperCase());
        return rows.isEmpty() ? 0 : SqlUtil.longOf(rows.get(0).get("id"));
    }

    private String dishNameOrEmpty(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT dish_name FROM prod_dish WHERE id = ?", id);
        return rows.isEmpty() ? "" : SqlUtil.str(rows.get(0).get("dish_name"));
    }

    private void assertCodeUnique(String code, long storeId, Long excludeId) {
        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*) FROM prod_dish
                WHERE tenant_id = ? AND store_id = ? AND dish_code = ? AND deleted_flag = 0
                """);
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), storeId, code));
        if (excludeId != null) {
            sql.append(" AND id <> ?");
            args.add(excludeId);
        }
        Long n = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        if (n != null && n > 0) throw new BizException("菜品编码已存在");
    }

    private String checkCode(Object value) {
        String code = SqlUtil.str(value);
        if (code.isEmpty()) throw new BizException("请输入菜品编码");
        if (!code.matches("[A-Za-z0-9_-]{1,32}")) throw new BizException("菜品编码仅支持字母、数字、下划线，且不超过 32 位");
        return code;
    }

    private String checkName(Object value) {
        String name = SqlUtil.str(value);
        if (name.isEmpty()) throw new BizException("请输入菜品名称");
        if (name.length() < 2 || name.length() > 30) throw new BizException("菜品名称长度需为 2-30 个字");
        return name;
    }

    private BigDecimal qty(Object value, BigDecimal def, String label) {
        String text = SqlUtil.str(value);
        if (text.isEmpty()) return def;
        BigDecimal d;
        try {
            d = new BigDecimal(text);
        } catch (Exception e) {
            throw new BizException(label + "需为数字");
        }
        if (d.compareTo(BigDecimal.ZERO) < 0) throw new BizException(label + "不能小于 0");
        if (d.multiply(new BigDecimal("2")).stripTrailingZeros().scale() > 0) {
            throw new BizException(label + "需为 0.5 的倍数");
        }
        return d.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal money(Object value, BigDecimal def) {
        String text = SqlUtil.str(value);
        if (text.isEmpty()) return def;
        BigDecimal d;
        try {
            d = new BigDecimal(text);
        } catch (Exception e) {
            throw new BizException("金额格式不正确");
        }
        if (d.compareTo(BigDecimal.ZERO) < 0) throw new BizException("金额不能小于 0");
        return d.setScale(2, RoundingMode.HALF_UP);
    }

    private boolean boolOf(Object v) {
        if (v == null) return false;
        if (v instanceof Boolean b) return b;
        String s = String.valueOf(v);
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    private Object timestamp(Object v) {
        String s = SqlUtil.str(v);
        if (s.isEmpty()) return null;
        try {
            return java.sql.Timestamp.valueOf(s.replace("T", " ").length() == 16 ? s.replace("T", " ") + ":00" : s.replace("T", " "));
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal dec(Object v) {
        BigDecimal d = SqlUtil.dec(v, null);
        return d == null ? BigDecimal.ZERO : d;
    }

    private BigDecimal effective(Map<String, Object> override, String key, Object base) {
        if (override == null) return dec(base);
        BigDecimal v = SqlUtil.dec(override.get(key), null);
        if (v == null || v.compareTo(BigDecimal.ZERO) == 0) return dec(base);
        return v;
    }

    private boolean storeScoped() {
        return Ctx.user() != null && Ctx.user().isStoreScoped();
    }

    private long requireStore() {
        long sid = Ctx.currentStoreId();
        if (sid <= 0) throw new BizException("请先选择门店");
        return sid;
    }

    private int parseStatus(String text) {
        String v = text == null ? "" : text.trim();
        if (v.isEmpty() || "启用".equals(v) || "1".equals(v)) return 1;
        if ("停用".equals(v) || "0".equals(v)) return 0;
        throw new BizException("状态值不正确，仅支持启用/停用");
    }

    private String text(DataFormatter formatter, Row row, int index) {
        Cell cell = row.getCell(index);
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private Map<String, Object> importFail(int row, String code, String name, String reason) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("row", row);
        f.put("dishCode", code);
        f.put("dishName", name);
        f.put("reason", reason);
        return f;
    }

    private Map<String, Object> imageFail(String fileName, String reason) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("fileName", fileName);
        f.put("reason", reason);
        return f;
    }

    private Map<String, Object> skip(long id, String name, String reason) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("id", String.valueOf(id));
        f.put("dishName", name);
        f.put("reason", reason);
        return f;
    }

    private String dishTypeName(int type) {
        return switch (type) {
            case 2 -> "套餐";
            case 3 -> "押金/虚拟";
            case 4 -> "称重菜";
            default -> "普通菜品";
        };
    }

    private String extOf(String filename) {
        if (filename == null) return "";
        int i = filename.lastIndexOf('.');
        return i < 0 ? "" : filename.substring(i + 1).toLowerCase();
    }

    private void assertImage(String ext, long size) {
        if (!IMAGE_EXT.contains(ext)) throw new BizException("仅支持 jpg/png/webp 图片");
        if (size > MAX_IMAGE_SIZE) throw new BizException("单张图片不能超过 2MB");
    }

    private String num(Object v) {
        BigDecimal d = SqlUtil.dec(v, null);
        return d == null ? "0" : d.stripTrailingZeros().toPlainString();
    }

    private static String placeholders(int n) {
        return String.join(",", java.util.Collections.nCopies(n, "?"));
    }

    private static Object[] merge(Object first, List<?> rest) {
        Object[] arr = new Object[rest.size() + 1];
        arr[0] = first;
        for (int i = 0; i < rest.size(); i++) arr[i + 1] = rest.get(i);
        return arr;
    }

    /** 供导入/上传使用 */
    public Path uploadRoot() {
        return uploadRoot;
    }
}

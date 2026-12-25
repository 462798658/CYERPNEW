package com.chainpos.trade;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class TradeService {
    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public TradeService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    private Long resolveStore(Long requested) {
        Long current = Ctx.currentStoreId();
        if (requested != null && requested > 0) {
            if (!Ctx.hasStore(requested)) throw new BizException(403, "无权操作该门店");
            return requested;
        }
        if (current == null || current == 0) throw new BizException("请选择门店");
        return current;
    }

    private Map<String, Object> mustOrder(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM trade_order WHERE id = ? AND tenant_id = ?",
                id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("订单不存在");
        return rows.get(0);
    }

    public List<Map<String, Object>> tableBoard(Long storeId) {
        Long sid = resolveStore(storeId);
        List<Map<String, Object>> areas = jdbc.queryForList("""
                SELECT id, area_name, area_type, category_ids FROM biz_area
                WHERE store_id = ? AND status = 1 AND deleted_flag = 0 ORDER BY sort, id
                """, sid);
        List<Map<String, Object>> tables = jdbc.queryForList("""
                SELECT id, area_id, table_name, table_code, seat_count, table_type, status, min_charge
                FROM biz_table WHERE store_id = ? AND status IN (1,2) AND deleted_flag = 0 ORDER BY sort, id
                """, sid);
        List<Map<String, Object>> sessions = jdbc.queryForList("""
                SELECT * FROM biz_table_session WHERE store_id = ? AND status IN (1,2,3) ORDER BY id DESC
                """, sid);
        Map<Long, Map<String, Object>> sessionByTable = new HashMap<>();
        for (Map<String, Object> s : sessions) {
            sessionByTable.putIfAbsent(SqlUtil.longOf(s.get("table_id")), s);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> a : areas) {
            Map<String, Object> area = new LinkedHashMap<>();
            area.put("id", SqlUtil.longOf(a.get("id")));
            area.put("areaName", a.get("area_name"));
            area.put("areaType", SqlUtil.intOf(a.get("area_type"), 1));
            area.put("categoryIds", parseCategoryIds(SqlUtil.str(a.get("category_ids"))));
            List<Map<String, Object>> ts = new ArrayList<>();
            for (Map<String, Object> t : tables) {
                if (SqlUtil.longOf(t.get("area_id")) != SqlUtil.longOf(a.get("id"))) continue;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", SqlUtil.longOf(t.get("id")));
                m.put("tableName", t.get("table_name"));
                m.put("tableCode", t.get("table_code"));
                m.put("seatCount", SqlUtil.intOf(t.get("seat_count"), 4));
                m.put("tableType", SqlUtil.intOf(t.get("table_type"), 1));
                m.put("status", SqlUtil.intOf(t.get("status"), 1));
                m.put("minCharge", t.get("min_charge"));
                Map<String, Object> s = sessionByTable.get(SqlUtil.longOf(t.get("id")));
                if (s != null) {
                    m.put("sessionId", SqlUtil.longOf(s.get("id")));
                    m.put("sessionStatus", SqlUtil.intOf(s.get("status"), 2));
                    m.put("guestCount", SqlUtil.intOf(s.get("guest_count"), 1));
                    m.put("totalAmount", s.get("total_amount"));
                    m.put("orderId", SqlUtil.longOf(s.get("order_id")));
                    m.put("openAt", SqlUtil.normalize(s.get("open_at")));
                }
                ts.add(m);
            }
            area.put("tables", ts);
            out.add(area);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> openTable(long tableId, Map<String, Object> body) {
        List<Map<String, Object>> tables = jdbc.queryForList(
                "SELECT * FROM biz_table WHERE id = ? AND deleted_flag = 0", tableId);
        if (tables.isEmpty()) throw new BizException("桌台不存在");
        Map<String, Object> table = tables.get(0);
        int tableStatus = SqlUtil.intOf(table.get("status"), 1);
        if (tableStatus != 1 && tableStatus != 2) throw new BizException("桌台已停用，无法开台");
        long storeId = SqlUtil.longOf(table.get("store_id"));
        if (!Ctx.hasStore(storeId)) throw new BizException(403, "无权操作该门店");
        long areaId = SqlUtil.longOf(table.get("area_id"));
        if (areaId > 0) {
            List<Map<String, Object>> areas = jdbc.queryForList(
                    "SELECT status FROM biz_area WHERE id = ? AND deleted_flag = 0", areaId);
            if (areas.isEmpty() || SqlUtil.intOf(areas.get(0).get("status"), 1) != 1) {
                throw new BizException("所属区域已停用，无法开台");
            }
        }
        Long active = jdbc.queryForObject("""
                SELECT COUNT(*) FROM biz_table_session WHERE table_id = ? AND status IN (1,2,3)
                """, Long.class, tableId);
        if (active != null && active > 0) throw new BizException("桌台已被占用");
        long sessionId = idGen.next();
        int guests = SqlUtil.intOf(body.get("guestCount"), 2);
        LocalDate today = LocalDate.now();
        jdbc.update("""
                INSERT INTO biz_table_session (id,tenant_id,store_id,table_id,session_no,business_date,guest_count,
                    order_count,total_amount,paid_amount,deposit_amount,status,open_at,open_by,remark,created_at)
                VALUES (?,?,?,?,?,?,?,0,0,0,0,2,CURRENT_TIMESTAMP,?,?,CURRENT_TIMESTAMP)
                """, sessionId, Ctx.tenantId(), storeId, tableId,
                "T" + tableId + System.currentTimeMillis(), today, guests, Ctx.userId(),
                SqlUtil.str(body.get("remark")));
        jdbc.update("UPDATE biz_table SET status = 2 WHERE id = ?", tableId);
        return Map.of("sessionId", sessionId, "guestCount", guests);
    }

    public Map<String, Object> storeMenu(Long storeId) {
        Long sid = resolveStore(storeId);
        List<Map<String, Object>> categoryRows = jdbc.queryForList("""
                SELECT id, parent_id, category_name, category_type, status FROM prod_category
                WHERE tenant_id = ? AND deleted_flag = 0 ORDER BY sort, id
                """, Ctx.tenantId());
        Map<Long, Map<String, Object>> categoryById = new HashMap<>();
        for (Map<String, Object> c : categoryRows) categoryById.put(SqlUtil.longOf(c.get("id")), c);
        Set<Long> allowedCategoryIds = new HashSet<>();
        for (Map<String, Object> c : categoryRows) {
            if (!categoryHidden(SqlUtil.longOf(c.get("id")), categoryById)) {
                allowedCategoryIds.add(SqlUtil.longOf(c.get("id")));
            }
        }
        List<Map<String, Object>> dishes = jdbc.queryForList("""
                SELECT d.id, d.dish_name, d.dish_code, d.pinyin_code, d.category_id, d.dish_type, d.sold_out,
                       d.image_url, d.description, d.min_qty, d.step_qty, d.order_limit_qty,
                       d.attr_market_price, d.attr_weigh, d.attr_discountable, d.attr_giftable,
                       d.attr_points, d.attr_stock, d.attr_service_fee, d.attr_multi_eat,
                       COALESCE(NULLIF(sd.sale_price,0), d.sale_price) AS price,
                       COALESCE(NULLIF(sd.member_price,0), d.member_price) AS member_price,
                       COALESCE(NULLIF(sd.member_price2,0), d.member_price2) AS member_price2,
                       COALESCE(NULLIF(sd.member_price3,0), d.member_price3) AS member_price3,
                       sd.sold_out AS store_sold_out
                FROM prod_store_dish sd JOIN prod_dish d ON d.id = sd.dish_id
                WHERE sd.store_id = ? AND sd.sale_status = 1 AND d.status = 1 AND d.deleted_flag = 0
                ORDER BY d.sort, d.id
                """, sid);
        Map<Long, List<Map<String, Object>>> specMap = new HashMap<>();
        for (Map<String, Object> s : jdbc.queryForList("""
                SELECT dish_id, spec_name, default_qty, price, member_price1, member_price2, member_price3, status
                FROM prod_dish_spec WHERE tenant_id = ? ORDER BY dish_id, sort, id
                """, Ctx.tenantId())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("specName", s.get("spec_name"));
            m.put("defaultQty", s.get("default_qty"));
            m.put("price", s.get("price"));
            m.put("memberPrice1", s.get("member_price1"));
            m.put("memberPrice2", s.get("member_price2"));
            m.put("memberPrice3", s.get("member_price3"));
            m.put("status", SqlUtil.intOf(s.get("status"), 1));
            specMap.computeIfAbsent(SqlUtil.longOf(s.get("dish_id")), k -> new ArrayList<>()).add(m);
        }
        Map<Long, List<Map<String, Object>>> practiceMap = new HashMap<>();
        Map<Long, Map<String, Object>> groupMap = new HashMap<>();
        for (Map<String, Object> p : jdbc.queryForList("""
                SELECT g.id AS group_id, g.dish_id, g.group_name, g.required_flag, g.max_select,
                       i.practice_name, i.add_type, i.add_amount, i.is_default
                FROM prod_dish_practice_group g
                LEFT JOIN prod_dish_practice_item i ON i.group_id = g.id
                WHERE g.tenant_id = ?
                ORDER BY g.dish_id, g.sort, g.id, i.sort, i.id
                """, Ctx.tenantId())) {
            long gid = SqlUtil.longOf(p.get("group_id"));
            Map<String, Object> group = groupMap.get(gid);
            if (group == null) {
                group = new LinkedHashMap<>();
                group.put("groupName", p.get("group_name"));
                group.put("required", SqlUtil.intOf(p.get("required_flag"), 0) == 1);
                group.put("maxSelect", SqlUtil.intOf(p.get("max_select"), 0));
                group.put("items", new ArrayList<Map<String, Object>>());
                groupMap.put(gid, group);
                practiceMap.computeIfAbsent(SqlUtil.longOf(p.get("dish_id")), k -> new ArrayList<>()).add(group);
            }
            if (p.get("practice_name") != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> items = (List<Map<String, Object>>) group.get("items");
                Map<String, Object> im = new LinkedHashMap<>();
                im.put("practiceName", p.get("practice_name"));
                im.put("addType", SqlUtil.intOf(p.get("add_type"), 0));
                im.put("addAmount", p.get("add_amount"));
                im.put("isDefault", SqlUtil.intOf(p.get("is_default"), 0) == 1);
                items.add(im);
            }
        }

        List<Map<String, Object>> cats = new ArrayList<>();
        for (Map<String, Object> c : categoryRows) {
            if (!allowedCategoryIds.contains(SqlUtil.longOf(c.get("id")))) continue;
            cats.add(new LinkedHashMap<>(Map.of(
                    "id", SqlUtil.longOf(c.get("id")),
                    "name", c.get("category_name"),
                    "categoryType", SqlUtil.intOf(c.get("category_type"), 1))));
        }
        List<Map<String, Object>> ds = new ArrayList<>();
        for (Map<String, Object> d : dishes) {
            long categoryId = SqlUtil.longOf(d.get("category_id"));
            if (categoryId > 0 && !allowedCategoryIds.contains(categoryId)) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(d.get("id")));
            m.put("name", d.get("dish_name"));
            m.put("dishCode", d.get("dish_code"));
            m.put("pinyinCode", d.get("pinyin_code"));
            m.put("price", d.get("price"));
            m.put("memberPrice", d.get("member_price"));
            m.put("memberPrice2", d.get("member_price2"));
            m.put("memberPrice3", d.get("member_price3"));
            m.put("categoryId", SqlUtil.longOf(d.get("category_id")));
            m.put("dishType", SqlUtil.intOf(d.get("dish_type"), 1));
            m.put("imageUrl", d.get("image_url"));
            m.put("description", d.get("description"));
            m.put("minQty", d.get("min_qty"));
            m.put("stepQty", d.get("step_qty"));
            m.put("orderLimitQty", SqlUtil.intOf(d.get("order_limit_qty"), 0));
            m.put("marketPrice", SqlUtil.intOf(d.get("attr_market_price"), 0) == 1);
            m.put("weigh", SqlUtil.intOf(d.get("attr_weigh"), 0) == 1);
            Map<String, Object> attrs = new LinkedHashMap<>();
            attrs.put("discountable", SqlUtil.intOf(d.get("attr_discountable"), 1) == 1);
            attrs.put("giftable", SqlUtil.intOf(d.get("attr_giftable"), 0) == 1);
            attrs.put("points", SqlUtil.intOf(d.get("attr_points"), 1) == 1);
            attrs.put("stock", SqlUtil.intOf(d.get("attr_stock"), 1) == 1);
            attrs.put("serviceFee", SqlUtil.intOf(d.get("attr_service_fee"), 0) == 1);
            attrs.put("multiEat", SqlUtil.intOf(d.get("attr_multi_eat"), 0) == 1);
            m.put("attrs", attrs);
            m.put("specs", specMap.getOrDefault(SqlUtil.longOf(d.get("id")), List.of()));
            m.put("practiceGroups", practiceMap.getOrDefault(SqlUtil.longOf(d.get("id")), List.of()));
            m.put("soldOut", SqlUtil.intOf(d.get("sold_out"), 0));
            m.put("storeSoldOut", SqlUtil.intOf(d.get("store_sold_out"), 0));
            ds.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("categories", cats);
        out.put("dishes", ds);
        return out;
    }

    private boolean categoryHidden(long id, Map<Long, Map<String, Object>> categoryById) {
        Set<Long> seen = new HashSet<>();
        long cur = id;
        while (cur > 0 && seen.add(cur)) {
            Map<String, Object> row = categoryById.get(cur);
            if (row == null) return false;
            if (SqlUtil.intOf(row.get("status"), 1) != 1) return true;
            cur = SqlUtil.longOf(row.get("parent_id"));
        }
        return false;
    }

    @Transactional
    public Map<String, Object> createOrder(Map<String, Object> body) {
        Long storeId = resolveStore(SqlUtil.longOf(body.get("storeId")));
        long sessionId = SqlUtil.longOf(body.get("tableSessionId"));
        Map<String, Object> session = null;
        long tableId = SqlUtil.longOf(body.get("tableId"));
        if (sessionId > 0) {
            List<Map<String, Object>> list = jdbc.queryForList("SELECT * FROM biz_table_session WHERE id = ?", sessionId);
            if (!list.isEmpty()) {
                session = list.get(0);
                tableId = SqlUtil.longOf(session.get("table_id"));
            }
        }
        long orderId = idGen.next();
        LocalDate today = LocalDate.now();
        String tableName = "";
        if (tableId > 0) {
            List<Map<String, Object>> t = jdbc.queryForList("SELECT table_name FROM biz_table WHERE id = ?", tableId);
            if (!t.isEmpty()) tableName = SqlUtil.str(t.get(0).get("table_name"));
        }
        int guests = SqlUtil.intOf(body.get("guestCount"), session == null ? 1 : SqlUtil.intOf(session.get("guest_count"), 1));
        long memberId = SqlUtil.longOf(body.get("memberId"));
        String cardNo = "";
        if (memberId > 0) {
            List<Map<String, Object>> m = jdbc.queryForList("SELECT card_no FROM mem_member WHERE id = ?", memberId);
            if (!m.isEmpty()) cardNo = SqlUtil.str(m.get(0).get("card_no"));
        }
        jdbc.update("""
                INSERT INTO trade_order (id,tenant_id,store_id,business_date,order_no,order_type,channel,table_session_id,
                    table_id,table_name,guest_count,member_id,member_card_no,status,original_amount,payable_amount,paid_amount,
                    credit_amount,discount_amount,refund_amount,cost_amount,gross_profit,coupon_discount_amount,round_off,
                    cashier_id,shift_id,remark,created_by,created_at,updated_at)
                VALUES (?,?,?,?,?,?,1,?,?,?,?,?,?,1,0,0,0,0,0,0,0,0,0,0,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """, orderId, Ctx.tenantId(), storeId, today,
                "D" + storeId + System.currentTimeMillis(), SqlUtil.intOf(body.get("orderType"), 1),
                sessionId, tableId, tableName, guests, memberId, cardNo, Ctx.userId(),
                currentShiftId(storeId), SqlUtil.str(body.get("remark")), Ctx.userId());
        List<?> items = body.get("items") instanceof List<?> l ? l : List.of();
        for (Object o : items) {
            if (o instanceof Map<?, ?> m) addItem(orderId, storeId, tableId, m);
        }
        recalc(orderId);
        if (session != null) {
            BigDecimal total = jdbc.queryForObject("SELECT payable_amount FROM trade_order WHERE id = ?", BigDecimal.class, orderId);
            jdbc.update("""
                    UPDATE biz_table_session SET order_count = order_count + 1, total_amount = ?, order_id = ?, status = 2
                    WHERE id = ?
                    """, total, orderId, sessionId);
        }
        return orderView(orderId);
    }

    private void addItem(long orderId, long storeId, long tableId, Map<?, ?> m) {
        long dishId = SqlUtil.longOf(m.get("dishId"));
        BigDecimal qty = SqlUtil.dec(m.get("qty"), BigDecimal.ONE);
        if (dishId == 0 || qty.signum() <= 0) return;
        List<Map<String, Object>> dishes = jdbc.queryForList("""
                SELECT d.id,d.dish_name,d.category_id,d.cost_price,d.sold_out,
                       COALESCE(NULLIF(sd.sale_price,0), d.sale_price) AS price
                FROM prod_dish d LEFT JOIN prod_store_dish sd ON sd.dish_id = d.id AND sd.store_id = ?
                WHERE d.id = ? AND d.tenant_id = ?
                """, storeId, dishId, Ctx.tenantId());
        if (dishes.isEmpty()) throw new BizException("菜品不存在：" + dishId);
        Map<String, Object> dish = dishes.get(0);
        if (SqlUtil.intOf(dish.get("sold_out"), 0) == 1) throw new BizException(dish.get("dish_name") + " 已估清");
        Set<Long> allowedCategories = areaCategoryIds(tableId);
        if (!allowedCategories.isEmpty()
                && !allowedCategories.contains(SqlUtil.longOf(dish.get("category_id")))) {
            throw new BizException("该区域不可售菜品：" + dish.get("dish_name"));
        }
        BigDecimal price = SqlUtil.dec(dish.get("price"), BigDecimal.ZERO);
        BigDecimal amount = price.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal cost = SqlUtil.dec(dish.get("cost_price"), BigDecimal.ZERO).multiply(qty).setScale(2, RoundingMode.HALF_UP);
        jdbc.update("""
                INSERT INTO trade_order_item (id,tenant_id,store_id,order_id,dish_id,dish_name,category_id,unit_price,qty,
                    amount,discount_amount,net_amount,cost_price,cost_amount,flavor_text,status,created_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,0,?,?,?,?,1,CURRENT_TIMESTAMP)
                """, idGen.next(), Ctx.tenantId(), storeId, orderId, dishId, dish.get("dish_name"),
                SqlUtil.longOf(dish.get("category_id")), price, qty, amount, amount,
                SqlUtil.dec(dish.get("cost_price"), BigDecimal.ZERO), cost, SqlUtil.str(m.get("flavorText")));
    }

    private Set<Long> areaCategoryIds(long tableId) {
        if (tableId <= 0) return Set.of();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.category_ids FROM biz_table t JOIN biz_area a ON a.id = t.area_id
                WHERE t.id = ? AND t.deleted_flag = 0 AND a.deleted_flag = 0
                """, tableId);
        if (rows.isEmpty()) return Set.of();
        return parseCategoryIds(SqlUtil.str(rows.get(0).get("category_ids")));
    }

    private Set<Long> parseCategoryIds(String text) {
        if (text == null || text.isBlank()) return Set.of();
        if (text.startsWith("[")) text = text.substring(1);
        if (text.endsWith("]")) text = text.substring(0, text.length() - 1);
        Set<Long> ids = new LinkedHashSet<>();
        for (String part : text.split(",")) {
            long id = SqlUtil.longOf(part.trim());
            if (id > 0) ids.add(id);
        }
        return ids;
    }

    private void recalc(long orderId) {
        Map<String, Object> agg = jdbc.queryForMap("""
                SELECT COALESCE(SUM(amount),0) AS amount, COALESCE(SUM(cost_amount),0) AS cost
                FROM trade_order_item WHERE order_id = ? AND status = 1
                """, orderId);
        BigDecimal amount = SqlUtil.dec(agg.get("amount"), BigDecimal.ZERO);
        BigDecimal cost = SqlUtil.dec(agg.get("cost"), BigDecimal.ZERO);
        jdbc.update("""
                UPDATE trade_order SET original_amount = ?, payable_amount = ?, cost_amount = ?, gross_profit = ?,
                    updated_at = CURRENT_TIMESTAMP WHERE id = ?
                """, amount, amount, cost, amount.subtract(cost), orderId);
    }

    @Transactional
    public Map<String, Object> addItems(long orderId, Map<String, Object> body) {
        Map<String, Object> order = mustOrder(orderId);
        int status = SqlUtil.intOf(order.get("status"), 1);
        if (status == 4 || status == 5 || status == 7 || status == 8) throw new BizException("订单已结账，不能加菜");
        long storeId = SqlUtil.longOf(order.get("store_id"));
        long tableId = SqlUtil.longOf(order.get("table_id"));
        List<?> items = body.get("items") instanceof List<?> l ? l : List.of();
        for (Object o : items) {
            if (o instanceof Map<?, ?> m) addItem(orderId, storeId, tableId, m);
        }
        recalc(orderId);
        return orderView(orderId);
    }

    @Transactional
    public Map<String, Object> bindMember(long orderId, long memberId) {
        mustOrder(orderId);
        String card = "";
        if (memberId > 0) {
            List<Map<String, Object>> m = jdbc.queryForList("SELECT card_no FROM mem_member WHERE id = ? AND tenant_id = ?",
                    memberId, Ctx.tenantId());
            if (m.isEmpty()) throw new BizException("会员不存在");
            card = SqlUtil.str(m.get(0).get("card_no"));
        }
        jdbc.update("UPDATE trade_order SET member_id = ?, member_card_no = ? WHERE id = ?", memberId, card, orderId);
        return orderView(orderId);
    }

    @Transactional
    public Map<String, Object> returnDish(long orderId, Map<String, Object> body) {
        Map<String, Object> order = mustOrder(orderId);
        long itemId = SqlUtil.longOf(body.get("itemId"));
        BigDecimal qty = SqlUtil.dec(body.get("qty"), BigDecimal.ONE);
        List<Map<String, Object>> items = jdbc.queryForList("SELECT * FROM trade_order_item WHERE id = ? AND order_id = ?",
                itemId, orderId);
        if (items.isEmpty()) throw new BizException("明细不存在");
        Map<String, Object> item = items.get(0);
        BigDecimal oldQty = SqlUtil.dec(item.get("qty"), BigDecimal.ZERO);
        BigDecimal newQty = oldQty.subtract(qty);
        if (newQty.signum() <= 0) {
            jdbc.update("UPDATE trade_order_item SET status = 0 WHERE id = ?", itemId);
        } else {
            BigDecimal unit = SqlUtil.dec(item.get("unit_price"), BigDecimal.ZERO);
            BigDecimal cost = SqlUtil.dec(item.get("cost_price"), BigDecimal.ZERO);
            jdbc.update("""
                    UPDATE trade_order_item SET qty = ?, amount = ?, net_amount = ?, cost_amount = ? WHERE id = ?
                    """, newQty, unit.multiply(newQty), unit.multiply(newQty), cost.multiply(newQty), itemId);
        }
        recalc(orderId);
        BigDecimal amount = SqlUtil.dec(item.get("unit_price"), BigDecimal.ZERO).multiply(qty);
        jdbc.update("""
                INSERT INTO trade_sensitive_log (id,tenant_id,store_id,business_date,order_id,oper_type,amount,reason,user_id,created_at)
                VALUES (?,?,?,?,?,1,?,?,?,CURRENT_TIMESTAMP)
                """, idGen.next(), Ctx.tenantId(), SqlUtil.longOf(order.get("store_id")),
                LocalDate.now(), orderId, amount, SqlUtil.str(body.get("reason")), Ctx.userId());
        return orderView(orderId);
    }

    public Map<String, Object> orderView(long orderId) {
        Map<String, Object> order = mustOrder(orderId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("order", SqlUtil.camelRow(order));
        out.put("items", SqlUtil.camelRows(jdbc.queryForList(
                "SELECT * FROM trade_order_item WHERE order_id = ? ORDER BY id", orderId)));
        out.put("payments", SqlUtil.camelRows(jdbc.queryForList(
                "SELECT * FROM trade_payment WHERE order_id = ? ORDER BY id", orderId)));
        return out;
    }

    public Map<String, Object> orderPage(String keyword, Integer status, String dateStart, String dateEnd,
                                          Long storeId, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        StringBuilder where = new StringBuilder(" WHERE tenant_id = ? AND store_id = ?");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), sid));
        if (status != null && status >= 0) {
            where.append(" AND status = ?");
            args.add(status);
        }
        if (dateStart != null && !dateStart.isBlank()) {
            where.append(" AND business_date >= ?");
            args.add(LocalDate.parse(dateStart));
        }
        if (dateEnd != null && !dateEnd.isBlank()) {
            where.append(" AND business_date <= ?");
            args.add(LocalDate.parse(dateEnd));
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (order_no LIKE ? OR table_name LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM trade_order" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM trade_order" + where + " ORDER BY id DESC LIMIT ? OFFSET ?", args.toArray());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("records", SqlUtil.camelRows(rows));
        return out;
    }

    @Transactional
    public Map<String, Object> checkout(long orderId, Map<String, Object> body) {
        Map<String, Object> order = mustOrder(orderId);
        int status = SqlUtil.intOf(order.get("status"), 1);
        if (status == 4 || status == 5) throw new BizException("订单已结账");
        long storeId = SqlUtil.longOf(order.get("store_id"));
        LocalDate bd = SqlUtil.date(order.get("business_date"));
        BigDecimal payable = SqlUtil.dec(order.get("payable_amount"), BigDecimal.ZERO);
        BigDecimal roundOff = SqlUtil.dec(body.get("roundOff"), BigDecimal.ZERO);
        payable = payable.subtract(roundOff).max(BigDecimal.ZERO);
        long corpId = SqlUtil.longOf(body.get("corpId"));
        long shiftId = currentShiftId(storeId);

        if (corpId > 0) {
            jdbc.update("""
                    UPDATE trade_order SET status = 5, credit_amount = ?, paid_amount = 0, round_off = ?,
                        checkout_at = CURRENT_TIMESTAMP, shift_id = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?
                    """, payable, roundOff, shiftId, orderId);
            String billNo = "C" + System.currentTimeMillis();
            jdbc.update("""
                    INSERT INTO trade_credit_bill (id,tenant_id,store_id,business_date,bill_no,corp_id,order_id,amount,
                        settled_amount,status,signer_name,bill_at,created_at)
                    VALUES (?,?,?,?,?,?,?,?,0,1,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, idGen.next(), Ctx.tenantId(), storeId, bd, billNo, corpId, orderId, payable,
                    SqlUtil.str(body.get("signerName")));
            jdbc.update("UPDATE trade_credit_corp SET balance = balance + ? WHERE id = ? AND tenant_id = ?",
                    payable, corpId, Ctx.tenantId());
        } else {
            List<?> payments = body.get("payments") instanceof List<?> l ? l : List.of();
            BigDecimal paid = BigDecimal.ZERO;
            for (Object o : payments) {
                if (!(o instanceof Map<?, ?> p)) continue;
                BigDecimal amount = SqlUtil.dec(p.get("amount"), BigDecimal.ZERO);
                int payType = SqlUtil.intOf(p.get("payType"), 1);
                String method = SqlUtil.str(p.get("methodCode"));
                if (method.isBlank()) method = switch (payType) {
                    case 1 -> "CASH";
                    case 2 -> "WECHAT";
                    case 3 -> "ALIPAY";
                    case 4 -> "BANK";
                    case 5 -> "MEMBER";
                    default -> "OTHER";
                };
                paid = paid.add(amount);
                jdbc.update("""
                        INSERT INTO trade_payment (id,tenant_id,store_id,business_date,order_id,pay_no,pay_type,method_code,
                            amount,status,paid_at,created_at)
                        VALUES (?,?,?,?,?,?,?,?,?,1,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                        """, idGen.next(), Ctx.tenantId(), storeId, bd, orderId,
                        "P" + orderId + "-" + payType + "-" + System.nanoTime(), payType, method, amount);
            }
            if (paid.compareTo(payable) < 0) throw new BizException("支付金额不足，应收 ￥" + payable);
            jdbc.update("""
                    UPDATE trade_order SET status = 4, paid_amount = ?, round_off = ?, checkout_at = CURRENT_TIMESTAMP,
                        shift_id = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?
                    """, paid, roundOff, shiftId, orderId);
        }
        long sessionId = SqlUtil.longOf(order.get("table_session_id"));
        long tableId = SqlUtil.longOf(order.get("table_id"));
        if (sessionId > 0) {
            jdbc.update("UPDATE biz_table_session SET status = 4, close_at = CURRENT_TIMESTAMP, total_amount = ? WHERE id = ?",
                    payable, sessionId);
        }
        if (tableId > 0) jdbc.update("UPDATE biz_table SET status = 1 WHERE id = ?", tableId);
        if (shiftId > 0) {
            jdbc.update("""
                    UPDATE trade_shift SET order_count = order_count + 1, paid_amount = paid_amount + ? WHERE id = ?
                    """, payable, shiftId);
        }
        deductStock(orderId, storeId);
        return orderView(orderId);
    }

    private void deductStock(long orderId, long storeId) {
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT dish_id, qty FROM trade_order_item WHERE order_id = ? AND status = 1", orderId);
        for (Map<String, Object> item : items) {
            List<Map<String, Object>> recipes = jdbc.queryForList(
                    "SELECT material_id, qty FROM inv_dish_recipe WHERE dish_id = ? AND tenant_id = ?",
                    SqlUtil.longOf(item.get("dish_id")), Ctx.tenantId());
            for (Map<String, Object> r : recipes) {
                BigDecimal use = SqlUtil.dec(r.get("qty"), BigDecimal.ZERO)
                        .multiply(SqlUtil.dec(item.get("qty"), BigDecimal.ZERO));
                applyStock(storeId, SqlUtil.longOf(r.get("material_id")), use.negate(), 2, "O" + orderId);
            }
        }
    }

    private void applyStock(long storeId, long materialId, BigDecimal delta, int direction, String bizNo) {
        Long warehouseId = jdbc.query("SELECT id FROM inv_warehouse WHERE store_id = ? AND status = 1 ORDER BY id LIMIT 1",
                rs -> rs.next() ? rs.getLong(1) : null, storeId);
        if (warehouseId == null) return;
        List<Map<String, Object>> stocks = jdbc.queryForList(
                "SELECT * FROM inv_stock WHERE store_id = ? AND warehouse_id = ? AND material_id = ?",
                storeId, warehouseId, materialId);
        BigDecimal after;
        if (stocks.isEmpty()) {
            after = delta;
            jdbc.update("""
                    INSERT INTO inv_stock (id,tenant_id,store_id,warehouse_id,material_id,qty,cost_price,amount,updated_at)
                    VALUES (?,?,?,?,?,?,0,0,CURRENT_TIMESTAMP)
                    """, idGen.next(), Ctx.tenantId(), storeId, warehouseId, materialId, after);
        } else {
            Map<String, Object> stock = stocks.get(0);
            after = SqlUtil.dec(stock.get("qty"), BigDecimal.ZERO).add(delta);
            jdbc.update("UPDATE inv_stock SET qty = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    after, stock.get("id"));
        }
        jdbc.update("""
                INSERT INTO inv_stock_txn (id,tenant_id,store_id,warehouse_id,material_id,txn_type,direction,qty,qty_after,
                    cost_price,biz_no,created_at)
                VALUES (?,?,?,?,?,?,?,?,?,0,?,CURRENT_TIMESTAMP)
                """, idGen.next(), Ctx.tenantId(), storeId, warehouseId, materialId, 2, direction,
                delta.abs(), after, bizNo);
    }

    @Transactional
    public Map<String, Object> refund(long orderId, Map<String, Object> body) {
        Map<String, Object> order = mustOrder(orderId);
        int status = SqlUtil.intOf(order.get("status"), 1);
        if (status != 4 && status != 5) throw new BizException("仅已结账订单可退款");
        BigDecimal paid = SqlUtil.dec(order.get("paid_amount"), BigDecimal.ZERO);
        BigDecimal amount = SqlUtil.dec(body.get("amount"), paid);
        if (amount.signum() <= 0) throw new BizException("退款金额必须大于 0");
        long storeId = SqlUtil.longOf(order.get("store_id"));
        LocalDate bd = SqlUtil.date(order.get("business_date"));
        jdbc.update("""
                INSERT INTO trade_refund (id,tenant_id,store_id,business_date,order_id,refund_no,amount,reason,refund_type,status,created_by,created_at)
                VALUES (?,?,?,?,?,?,?,?,1,1,?,CURRENT_TIMESTAMP)
                """, idGen.next(), Ctx.tenantId(), storeId, bd, orderId, "R" + orderId + System.nanoTime(),
                amount, SqlUtil.str(body.get("reason")), Ctx.userId());
        jdbc.update("UPDATE trade_payment SET status = 2 WHERE order_id = ?", orderId);
        jdbc.update("""
                UPDATE trade_order SET status = 7, paid_amount = GREATEST(paid_amount - ?,0), refund_amount = refund_amount + ?,
                    updated_at = CURRENT_TIMESTAMP WHERE id = ?
                """, amount, amount, orderId);
        jdbc.update("""
                INSERT INTO trade_sensitive_log (id,tenant_id,store_id,business_date,order_id,oper_type,amount,reason,user_id,created_at)
                VALUES (?,?,?,?,?,2,?,?,?,CURRENT_TIMESTAMP)
                """, idGen.next(), Ctx.tenantId(), storeId, bd, orderId, amount,
                SqlUtil.str(body.get("reason")), Ctx.userId());
        long shiftId = SqlUtil.longOf(order.get("shift_id"));
        if (shiftId > 0) jdbc.update("UPDATE trade_shift SET refund_amount = refund_amount + ? WHERE id = ?", amount, shiftId);
        return orderView(orderId);
    }

    @Transactional
    public Map<String, Object> reverse(long orderId, Map<String, Object> body) {
        Map<String, Object> order = mustOrder(orderId);
        int status = SqlUtil.intOf(order.get("status"), 1);
        if (status != 4 && status != 5) throw new BizException("仅已结账订单可反结账");
        long storeId = SqlUtil.longOf(order.get("store_id"));
        jdbc.update("""
                UPDATE trade_order SET status = 8, paid_amount = 0, updated_at = CURRENT_TIMESTAMP WHERE id = ?
                """, orderId);
        jdbc.update("""
                INSERT INTO trade_sensitive_log (id,tenant_id,store_id,business_date,order_id,oper_type,amount,reason,user_id,created_at)
                VALUES (?,?,?,?,?,3,?,?,?,CURRENT_TIMESTAMP)
                """, idGen.next(), Ctx.tenantId(), storeId, SqlUtil.date(order.get("business_date")), orderId,
                SqlUtil.dec(order.get("paid_amount"), BigDecimal.ZERO), SqlUtil.str(body.get("reason")), Ctx.userId());
        return orderView(orderId);
    }

    // ---------------- 交班 ----------------
    public Map<String, Object> shiftCurrent(Long storeId) {
        Long sid = resolveStore(storeId);
        List<Map<String, Object>> list = jdbc.queryForList("""
                SELECT * FROM trade_shift WHERE store_id = ? AND cashier_id = ? AND status = 0 ORDER BY id DESC LIMIT 1
                """, sid, Ctx.userId());
        return list.isEmpty() ? null : SqlUtil.camelRow(list.get(0));
    }

    @Transactional
    public Map<String, Object> shiftOpen(Map<String, Object> body) {
        Long sid = resolveStore(SqlUtil.longOf(body.get("storeId")));
        Map<String, Object> current = shiftCurrent(sid);
        if (current != null) throw new BizException("存在未交班的班次");
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO trade_shift (id,tenant_id,store_id,shift_no,shift_name,business_date,cashier_id,start_at,status,cash_should)
                VALUES (?,?,?,?,?,?,?,CURRENT_TIMESTAMP,0,?)
                """, id, Ctx.tenantId(), sid, "S" + sid + System.currentTimeMillis(),
                SqlUtil.str(body.get("shiftName")).isBlank() ? "早班" : SqlUtil.str(body.get("shiftName")),
                LocalDate.now(), Ctx.userId(), SqlUtil.dec(body.get("cashShould"), BigDecimal.ZERO));
        return shiftCurrent(sid);
    }

    @Transactional
    public Map<String, Object> shiftClose(long id, Map<String, Object> body) {
        List<Map<String, Object>> list = jdbc.queryForList("SELECT * FROM trade_shift WHERE id = ?", id);
        if (list.isEmpty()) throw new BizException("班次不存在");
        Map<String, Object> shift = list.get(0);
        long storeId = SqlUtil.longOf(shift.get("store_id"));
        BigDecimal cashShould = jdbc.queryForObject("""
                SELECT COALESCE(SUM(amount),0) FROM trade_payment p JOIN trade_order o ON o.id = p.order_id
                WHERE o.shift_id = ? AND p.status = 1 AND p.pay_type = 1
                """, BigDecimal.class, id);
        BigDecimal cashActual = SqlUtil.dec(body.get("cashActual"), cashShould);
        jdbc.update("""
                UPDATE trade_shift SET status = 1, end_at = CURRENT_TIMESTAMP, cash_should = ?, cash_actual = ?,
                    cash_diff = ?, remark = ? WHERE id = ?
                """, cashShould, cashActual, cashActual.subtract(cashShould),
                SqlUtil.str(body.get("remark")), id);
        jdbc.update("""
                UPDATE trade_shift SET
                    order_count = (SELECT COUNT(*) FROM trade_order o WHERE o.shift_id = ?),
                    order_amount = (SELECT COALESCE(SUM(payable_amount),0) FROM trade_order o WHERE o.shift_id = ?),
                    paid_amount = (SELECT COALESCE(SUM(paid_amount),0) FROM trade_order o WHERE o.shift_id = ?)
                WHERE id = ?
                """, id, id, id, id);
        List<Map<String, Object>> updated = jdbc.queryForList("SELECT * FROM trade_shift WHERE id = ?", id);
        return updated.isEmpty() ? Map.of() : SqlUtil.camelRow(updated.get(0));
    }

    public Map<String, Object> shiftPage(Long storeId, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM trade_shift WHERE store_id = ?", Long.class, sid);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.*, u.real_name AS cashier_name FROM trade_shift s
                LEFT JOIN sys_user u ON u.id = s.cashier_id
                WHERE s.store_id = ? ORDER BY s.id DESC LIMIT ? OFFSET ?
                """, sid, pageSize, (pageNum - 1) * pageSize);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = SqlUtil.camelRow(r);
            m.put("cashierName", r.get("cashier_name"));
            out.add(m);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("records", out);
        return result;
    }

    private long currentShiftId(long storeId) {
        Long id = jdbc.query("""
                SELECT id FROM trade_shift WHERE store_id = ? AND status = 0 ORDER BY id DESC LIMIT 1
                """, rs -> rs.next() ? rs.getLong(1) : null, storeId);
        return id == null ? 0L : id;
    }

    // ---------------- 日结 ----------------
    public Map<String, Object> dayClosePage(Long storeId, String businessDate, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        StringBuilder where = new StringBuilder(" WHERE store_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(sid);
        if (businessDate != null && !businessDate.isBlank()) {
            where.append(" AND business_date = ?");
            args.add(LocalDate.parse(businessDate));
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM fin_day_close" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM fin_day_close" + where + " ORDER BY business_date DESC, id DESC LIMIT ? OFFSET ?",
                args.toArray());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("records", SqlUtil.camelRows(rows));
        return out;
    }

    @Transactional
    public Map<String, Object> generateDayClose(Map<String, Object> body) {
        Long sid = resolveStore(SqlUtil.longOf(body.get("storeId")));
        LocalDate bd = body.get("businessDate") == null || String.valueOf(body.get("businessDate")).isBlank()
                ? LocalDate.now() : LocalDate.parse(String.valueOf(body.get("businessDate")).substring(0, 10));
        Map<String, Object> agg = jdbc.queryForMap("""
                SELECT COUNT(*) AS cnt, COALESCE(SUM(paid_amount),0) AS paid, COALESCE(SUM(credit_amount),0) AS credit,
                       COALESCE(SUM(refund_amount),0) AS refund, COALESCE(SUM(discount_amount),0) AS discount,
                       COALESCE(SUM(cost_amount),0) AS cost
                FROM trade_order WHERE store_id = ? AND business_date = ? AND status IN (4,5)
                """, sid, bd);
        BigDecimal cash = jdbc.queryForObject("""
                SELECT COALESCE(SUM(amount),0) FROM trade_payment WHERE store_id = ? AND business_date = ? AND status = 1 AND pay_type = 1
                """, BigDecimal.class, sid, bd);
        List<Map<String, Object>> exists = jdbc.queryForList(
                "SELECT id FROM fin_day_close WHERE store_id = ? AND business_date = ?", sid, bd);
        BigDecimal paid = SqlUtil.dec(agg.get("paid"), BigDecimal.ZERO);
        BigDecimal cost = SqlUtil.dec(agg.get("cost"), BigDecimal.ZERO);
        long id;
        String closeNo = "C" + sid + bd.toString().replace("-", "");
        if (exists.isEmpty()) {
            id = idGen.next();
            jdbc.update("""
                    INSERT INTO fin_day_close (id,tenant_id,store_id,business_date,close_no,order_count,paid_amount,credit_amount,
                        refund_amount,cash_amount,online_amount,discount_amount,cost_amount,gross_profit,status,generate_by,generate_at,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,1,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                    """, id, Ctx.tenantId(), sid, bd, closeNo, SqlUtil.longOf(agg.get("cnt")), paid,
                    SqlUtil.dec(agg.get("credit"), BigDecimal.ZERO), SqlUtil.dec(agg.get("refund"), BigDecimal.ZERO),
                    cash, paid.subtract(cash), SqlUtil.dec(agg.get("discount"), BigDecimal.ZERO), cost,
                    paid.subtract(cost), Ctx.userId());
        } else {
            id = SqlUtil.longOf(exists.get(0).get("id"));
            jdbc.update("""
                    UPDATE fin_day_close SET order_count=?, paid_amount=?, credit_amount=?, refund_amount=?, cash_amount=?,
                        online_amount=?, discount_amount=?, cost_amount=?, gross_profit=?, generate_by=?, generate_at=CURRENT_TIMESTAMP
                    WHERE id = ?
                    """, SqlUtil.longOf(agg.get("cnt")), paid, SqlUtil.dec(agg.get("credit"), BigDecimal.ZERO),
                    SqlUtil.dec(agg.get("refund"), BigDecimal.ZERO), cash, paid.subtract(cash),
                    SqlUtil.dec(agg.get("discount"), BigDecimal.ZERO), cost, paid.subtract(cost), Ctx.userId(), id);
        }
        return Map.of("dayCloseId", id, "closeNo", closeNo,
                "orderCount", SqlUtil.longOf(agg.get("cnt")), "paidAmount", paid);
    }

    public void dayCloseAction(long id, String action) {
        if ("verify".equals(action)) {
            jdbc.update("UPDATE fin_day_close SET status = 2, check_by = ?, check_at = CURRENT_TIMESTAMP WHERE id = ? AND status = 1",
                    Ctx.userId(), id);
        } else if ("lock".equals(action)) {
            jdbc.update("UPDATE fin_day_close SET status = 3, lock_at = CURRENT_TIMESTAMP WHERE id = ? AND status = 2",
                    id);
        } else {
            throw new BizException("未知操作");
        }
    }
}

package com.chainpos.report;

import com.chainpos.common.Ctx;
import com.chainpos.common.BizException;
import com.chainpos.security.PermissionService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class ReportService {
    private final JdbcTemplate jdbc;
    private final PermissionService perms;

    public ReportService(JdbcTemplate jdbc, PermissionService perms) {
        this.jdbc = jdbc;
        this.perms = perms;
    }

    private static final Map<String, String> REPORT_PERMS = Map.ofEntries(
            Map.entry("sales.dish-detail", "report:sales:dish-detail"),
            Map.entry("sales.category", "report:sales:category"),
            Map.entry("sales.rank", "report:sales:rank"),
            Map.entry("sales.combo", "report:sales:combo"),
            Map.entry("sales.sensitive", "report:sales:sensitive"),
            Map.entry("cashier.detail", "report:cashier:detail"),
            Map.entry("cashier.payment", "report:cashier:payment"),
            Map.entry("cashier.staff", "report:cashier:staff"),
            Map.entry("cashier.store", "report:cashier:store-business"),
            Map.entry("cashier.store-sales", "report:cashier:store-sales"),
            Map.entry("cashier.online", "report:cashier:online-pay"),
            Map.entry("cashier.reverse", "report:cashier:reverse"),
            Map.entry("cashier.groupon", "report:cashier:groupon"),
            Map.entry("business.orders", "report:business:order-detail"),
            Map.entry("business.shift", "report:business:shift"),
            Map.entry("business.reservation", "report:business:reservation"),
            Map.entry("business.flavor", "report:business:flavor"),
            Map.entry("business.o2o", "report:business:o2o"),
            Map.entry("business.cancel", "report:business:cancel"),
            Map.entry("business.guest", "report:business:guest"),
            Map.entry("operation.dish-cost", "report:operation:dish-cost"),
            Map.entry("operation.profit", "report:operation:profit"),
            Map.entry("operation.promotion", "report:operation:promotion"),
            Map.entry("member.txn", "member:report:txn-detail"),
            Map.entry("member.summary", "member:report:txn-summary"),
            Map.entry("member.point", "member:report:point"),
            Map.entry("member.consume", "member:report:consume"),
            Map.entry("inventory.inout", "inventory:report:in-out"),
            Map.entry("inventory.stock", "inventory:report:stock"),
            Map.entry("credit.report", "credit:report:view"),
            Map.entry("o2o.reconcile", "o2o:reconcile:list")
    );

    public Map<String, Object> dashboard(Long storeId) {
        perms.require("dashboard:view");
        Long sid = storeId == null ? Ctx.currentStoreId() : storeId;
        if (sid == null) {
            sid = 0L;
        }
        if (sid > 0 && !Ctx.hasStore(sid)) {
            throw new BizException(403, "无权查看该门店");
        }
        LocalDate today = LocalDate.now();
        String storeCond = sid > 0 ? " AND o.store_id = " + sid : "";
        String tenant = String.valueOf(Ctx.tenantId());

        Map<String, Object> kpi = new HashMap<>();
        Map<String, Object> rev = one("""
                SELECT COALESCE(SUM(o.payable_amount),0) AS revenue,
                       COALESCE(SUM(o.paid_amount),0) AS paid,
                       COALESCE(SUM(o.credit_amount),0) AS credit,
                       COALESCE(SUM(o.discount_amount),0) AS discount,
                       COALESCE(SUM(o.refund_amount),0) AS refund,
                       COALESCE(SUM(o.gross_profit),0) AS gross,
                       COALESCE(SUM(o.cost_amount),0) AS cost,
                       COALESCE(SUM(o.guest_count),0) AS guests,
                       COUNT(*) AS orders,
                       SUM(CASE WHEN o.order_type=1 THEN 1 ELSE 0 END) AS dine_in,
                       SUM(CASE WHEN o.order_type=2 THEN 1 ELSE 0 END) AS takeout,
                       SUM(CASE WHEN o.order_type=4 THEN 1 ELSE 0 END) AS groupon,
                       SUM(CASE WHEN o.order_type=3 THEN 1 ELSE 0 END) AS retail
                FROM trade_order o
                WHERE o.tenant_id = ? AND o.business_date = ? AND o.status IN (4,5)
                """ + storeCond, Long.parseLong(tenant), today);
        long orders = l(rev.get("orders"));
        BigDecimal revenue = d(rev.get("revenue"));
        BigDecimal paid = d(rev.get("paid"));
        kpi.put("revenue", revenue);
        kpi.put("paid", paid);
        kpi.put("credit", d(rev.get("credit")));
        kpi.put("discount", d(rev.get("discount")));
        kpi.put("refundAmount", d(rev.get("refund")));
        kpi.put("grossProfit", d(rev.get("gross")));
        kpi.put("grossRate", revenue.signum() == 0 ? BigDecimal.ZERO
                : d(rev.get("gross")).divide(revenue, 4, RoundingMode.HALF_UP));
        kpi.put("orders", orders);
        kpi.put("dineIn", l(rev.get("dine_in")));
        kpi.put("takeout", l(rev.get("takeout")));
        kpi.put("groupon", l(rev.get("groupon")));
        kpi.put("retail", l(rev.get("retail")));
        kpi.put("guests", l(rev.get("guests")));
        kpi.put("avgPrice", orders == 0 ? BigDecimal.ZERO : paid.divide(BigDecimal.valueOf(orders), 2, RoundingMode.HALF_UP));
        kpi.put("refundCount", oneLong("""
                SELECT COUNT(*) FROM trade_refund r
                WHERE r.tenant_id = ? AND r.business_date = ? %s
                """.formatted(sid > 0 ? " AND r.store_id = " + sid : ""), Ctx.tenantId(), today));
        kpi.put("payments", paymentsToday(tenant, sid, today));
        kpi.put("storeCount", oneLong("SELECT COUNT(*) FROM sys_store WHERE tenant_id = ? AND deleted_flag = 0",
                Ctx.tenantId()));

        List<Map<String, Object>> hourly = jdbc.queryForList("""
                SELECT EXTRACT(HOUR FROM o.checkout_at) AS `hour`, COALESCE(SUM(o.paid_amount),0) AS amount, COUNT(*) AS orders
                FROM trade_order o
                WHERE o.tenant_id = ? AND o.business_date = ? AND o.status IN (4,5) AND o.checkout_at IS NOT NULL
                """ + storeCond + " GROUP BY EXTRACT(HOUR FROM o.checkout_at) ORDER BY `hour`", Ctx.tenantId(), today);
        List<Map<String, Object>> trend = jdbc.queryForList("""
                SELECT o.business_date AS `date`, COALESCE(SUM(o.paid_amount),0) AS amount, COUNT(*) AS orders,
                       COALESCE(AVG(o.paid_amount),0) AS avg_price
                FROM trade_order o
                WHERE o.tenant_id = ? AND o.business_date >= ? AND o.business_date <= ? AND o.status IN (4,5)
                """ + storeCond + " GROUP BY o.business_date ORDER BY o.business_date",
                Ctx.tenantId(), today.minusDays(29), today);
        List<Map<String, Object>> categories = jdbc.queryForList("""
                SELECT c.category_name AS name, COALESCE(SUM(i.net_amount),0) AS amount, COALESCE(SUM(i.qty),0) AS qty
                FROM trade_order_item i
                JOIN trade_order o ON o.id = i.order_id
                LEFT JOIN prod_category c ON c.id = i.category_id
                WHERE o.tenant_id = ? AND o.business_date = ? AND o.status IN (4,5)
                """ + storeCond + " GROUP BY c.category_name ORDER BY amount DESC", Ctx.tenantId(), today);
        List<Map<String, Object>> topDishes = jdbc.queryForList("""
                SELECT i.dish_name AS name, COALESCE(SUM(i.qty),0) AS qty, COALESCE(SUM(i.net_amount),0) AS amount
                FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                WHERE o.tenant_id = ? AND o.business_date >= ? AND o.status IN (4,5)
                """ + storeCond + " GROUP BY i.dish_name ORDER BY qty DESC LIMIT 10",
                Ctx.tenantId(), today.minusDays(6));
        List<Map<String, Object>> stores = jdbc.queryForList("""
                SELECT s.id, s.store_name AS name, COALESCE(SUM(o.paid_amount),0) AS amount,
                       COUNT(o.id) AS orders
                FROM sys_store s LEFT JOIN trade_order o ON o.store_id = s.id AND o.business_date = ?
                     AND o.status IN (4,5)
                WHERE s.tenant_id = ? AND s.deleted_flag = 0
                GROUP BY s.id, s.store_name ORDER BY amount DESC
                """, today, Ctx.tenantId());
        long tableTotal = oneLong("SELECT COUNT(*) FROM biz_table WHERE tenant_id = ? AND status <> 0"
                + (sid > 0 ? " AND store_id = " + sid : ""), Ctx.tenantId());
        long tableOpen = oneLong("SELECT COUNT(*) FROM biz_table WHERE tenant_id = ? AND status = 2"
                + (sid > 0 ? " AND store_id = " + sid : ""), Ctx.tenantId());
        Map<String, Object> tables = new LinkedHashMap<>();
        tables.put("total", tableTotal);
        tables.put("open", tableOpen);
        tables.put("idle", Math.max(0, tableTotal - tableOpen));
        tables.put("waitCheckout", oneLong("""
                SELECT COUNT(*) FROM biz_table_session WHERE tenant_id = ? AND status = 3
                """ + (sid > 0 ? " AND store_id = " + sid : ""), Ctx.tenantId()));
        tables.put("turnoverRate", tableTotal == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(orders).divide(BigDecimal.valueOf(tableTotal), 2, RoundingMode.HALF_UP));

        Map<String, Object> marketing = new LinkedHashMap<>();
        marketing.put("couponUsed", oneLong("""
                SELECT COUNT(*) FROM mem_coupon WHERE tenant_id = ? AND status = 1 AND used_at >= ?
                """ + (sid > 0 ? " AND used_store_id = " + sid : ""), Ctx.tenantId(), today.atStartOfDay()));
        marketing.put("couponAmount", d(one("""
                SELECT COALESCE(SUM(o.coupon_discount_amount),0) AS v FROM trade_order o
                WHERE o.tenant_id = ? AND o.business_date = ? AND o.status IN (4,5)
                """ + storeCond, Ctx.tenantId(), today).get("v")));
        marketing.put("grouponCount", oneLong("""
                SELECT COUNT(*) FROM trade_groupon_voucher WHERE tenant_id = ? AND status = 1 AND business_date = ?
                """ + (sid > 0 ? " AND store_id = " + sid : ""), Ctx.tenantId(), today));
        marketing.put("grouponAmount", d(one("""
                SELECT COALESCE(SUM(verify_amount),0) AS v FROM trade_groupon_voucher
                WHERE tenant_id = ? AND status = 1 AND business_date = ?
                """ + (sid > 0 ? " AND store_id = " + sid : ""), Ctx.tenantId(), today).get("v")));
        marketing.put("memberAmount", d(one("""
                SELECT COALESCE(SUM(o.paid_amount),0) AS v FROM trade_order o
                WHERE o.tenant_id = ? AND o.business_date = ? AND o.status IN (4,5) AND o.member_id > 0
                """ + storeCond, Ctx.tenantId(), today).get("v")));
        marketing.put("memberOrders", oneLong("""
                SELECT COUNT(*) FROM trade_order o WHERE o.tenant_id = ? AND o.business_date = ?
                  AND o.status IN (4,5) AND o.member_id > 0
                """ + storeCond, Ctx.tenantId(), today));

        List<Map<String, Object>> alerts = new ArrayList<>();
        long pendingClose = oneLong("""
                SELECT COUNT(*) FROM sys_store s WHERE s.tenant_id = ? AND s.deleted_flag = 0
                  AND NOT EXISTS (SELECT 1 FROM fin_day_close c WHERE c.store_id = s.id AND c.business_date = ?
                                  AND c.status IN (2,3))
                """, Ctx.tenantId(), today.minusDays(1));
        if (pendingClose > 0) {
            alerts.add(alert("dayclose", pendingClose + " 家门店昨日日结未复核", "warning"));
        }
        long lowStock = oneLong("""
                SELECT COUNT(*) FROM inv_stock WHERE tenant_id = ? AND qty <= 10
                """ + (sid > 0 ? " AND store_id = " + sid : ""), Ctx.tenantId());
        if (lowStock > 0) {
            alerts.add(alert("stock", lowStock + " 个原料库存低于预警线", "danger"));
        }
        long offline = oneLong("""
                SELECT COUNT(*) FROM dev_device WHERE tenant_id = ? AND status = 0
                """ + (sid > 0 ? " AND store_id = " + sid : ""), Ctx.tenantId());
        if (offline > 0) {
            alerts.add(alert("device", offline + " 台设备离线", "danger"));
        }
        long bigRefund = oneLong("""
                SELECT COUNT(*) FROM trade_refund WHERE tenant_id = ? AND business_date = ? AND amount >= 500
                """, Ctx.tenantId(), today);
        if (bigRefund > 0) {
            alerts.add(alert("refund", bigRefund + " 笔大额退款待复核", "warning"));
        }
        long openTable = tableOpen;
        if (openTable > 0) {
            alerts.add(alert("table", openTable + " 张桌台正在使用中", "info"));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("businessDate", today);
        out.put("kpi", kpi);
        out.put("hourly", hourly);
        out.put("trend", trend);
        out.put("categories", categories);
        out.put("topDishes", topDishes);
        out.put("stores", stores);
        out.put("tables", tables);
        out.put("marketing", marketing);
        out.put("alerts", alerts);
        return out;
    }

    private Map<String, Object> alert(String type, String title, String level) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("title", title);
        m.put("level", level);
        return m;
    }

    private List<Map<String, Object>> paymentsToday(String tenant, Long sid, LocalDate today) {
        return jdbc.queryForList("""
                SELECT p.pay_type, p.method_code, COALESCE(SUM(p.amount),0) AS amount, COUNT(*) AS cnt
                FROM trade_payment p
                WHERE p.tenant_id = ? AND p.business_date = ? AND p.status = 1
                """ + (sid > 0 ? " AND p.store_id = " + sid : "") + " GROUP BY p.pay_type, p.method_code ORDER BY amount DESC",
                Ctx.tenantId(), today);
    }

    public Map<String, Object> report(String code, String start, String end, Long storeId, String keyword) {
        String perm = REPORT_PERMS.get(code);
        if (perm != null) {
            perms.require(perm);
        }
        LocalDate e = end == null || end.isBlank() ? LocalDate.now() : LocalDate.parse(end);
        LocalDate s = start == null || start.isBlank() ? e.minusDays(6) : LocalDate.parse(start);
        Long sid = storeId == null ? Ctx.currentStoreId() : storeId;
        if (sid == null) {
            sid = 0L;
        }
        if (sid > 0 && !Ctx.hasStore(sid)) {
            throw new BizException(403, "无权查看该门店");
        }
        String store = sid > 0 ? " AND store_id = " + sid : "";
        String ost = sid > 0 ? " AND o.store_id = " + sid : "";
        Long t = Ctx.tenantId();
        String kw = keyword == null ? "" : keyword.trim();

        return switch (code) {
            case "sales.dish-detail", "sales.rank", "sales.combo" -> {
                String extra = code.equals("sales.combo") ? " AND d.dish_type = 2" : "";
                String order = code.equals("sales.rank") ? " ORDER BY qty DESC LIMIT 50" : " ORDER BY amount DESC";
                yield table("菜品销售明细", cols("dish_name:菜品", "qty:数量", "amount:销售额", "cost:成本", "profit:毛利"),
                        jdbc.queryForList("""
                                SELECT i.dish_name AS dish_name, SUM(i.qty) AS qty, SUM(i.net_amount) AS amount,
                                       SUM(i.cost_amount) AS cost, SUM(i.net_amount - i.cost_amount) AS profit
                                FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                                LEFT JOIN prod_dish d ON d.id = i.dish_id
                                WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)
                                """ + ost + (kw.isEmpty() ? "" : " AND i.dish_name LIKE '%" + kw.replace("'", "") + "%'")
                                + extra + " GROUP BY i.dish_name" + order, t, s, e));
            }
            case "sales.category" -> table("菜品类别销售汇总",
                    cols("category_name:分类", "qty:数量", "amount:销售额", "profit:毛利"),
                    jdbc.queryForList("""
                            SELECT c.category_name AS category_name, SUM(i.qty) AS qty, SUM(i.net_amount) AS amount,
                                   SUM(i.net_amount - i.cost_amount) AS profit
                            FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                            LEFT JOIN prod_category c ON c.id = i.category_id
                            WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)
                            """ + ost + " GROUP BY c.category_name ORDER BY amount DESC", t, s, e));
            case "sales.sensitive" -> table("菜品敏感操作明细",
                    cols("created_at:时间", "oper_type:操作", "order_id:订单", "amount:金额", "reason:原因"),
                    jdbc.queryForList("""
                            SELECT created_at, oper_type, order_id, amount, reason FROM trade_sensitive_log
                            WHERE tenant_id = ? AND business_date BETWEEN ? AND ?
                            """ + store + " ORDER BY id DESC LIMIT 500", t, s, e));
            case "cashier.detail", "business.orders" -> table("订单明细",
                    cols("order_no:订单号", "table_name:桌台", "order_type:类型", "payable_amount:应收",
                            "paid_amount:实收", "discount_amount:优惠", "status:状态", "checkout_at:结账时间"),
                    jdbc.queryForList("""
                            SELECT o.order_no, o.table_name, o.order_type, o.payable_amount, o.paid_amount,
                                   o.discount_amount, o.status, o.checkout_at
                            FROM trade_order o
                            WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ?
                            """ + ost + " ORDER BY o.id DESC LIMIT 1000", t, s, e));
            case "cashier.payment" -> table("付款方式汇总",
                    cols("pay_type:支付方式", "cnt:笔数", "amount:金额"),
                    jdbc.queryForList("""
                            SELECT p.pay_type, COUNT(*) AS cnt, SUM(p.amount) AS amount FROM trade_payment p
                            WHERE p.tenant_id = ? AND p.business_date BETWEEN ? AND ? AND p.status = 1
                            """ + (sid > 0 ? " AND p.store_id = " + sid : "") + " GROUP BY p.pay_type ORDER BY amount DESC",
                            t, s, e));
            case "cashier.staff" -> table("收银员汇总",
                    cols("cashier_name:收银员", "cnt:订单数", "amount:实收金额"),
                    jdbc.queryForList("""
                            SELECT u.real_name AS cashier_name, COUNT(*) AS cnt, SUM(o.paid_amount) AS amount
                            FROM trade_order o LEFT JOIN sys_user u ON u.id = o.cashier_id
                            WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)
                            """ + ost + " GROUP BY u.real_name ORDER BY amount DESC", t, s, e));
            case "cashier.store", "cashier.store-sales" -> table("门店销售汇总",
                    cols("store_name:门店", "cnt:订单数", "paid:实收", "credit:挂账", "refund:退款"),
                    jdbc.queryForList("""
                            SELECT s.store_name, COUNT(o.id) AS cnt, COALESCE(SUM(o.paid_amount),0) AS paid,
                                   COALESCE(SUM(o.credit_amount),0) AS credit, COALESCE(SUM(o.refund_amount),0) AS refund
                            FROM sys_store s LEFT JOIN trade_order o ON o.store_id = s.id
                                 AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)
                            WHERE s.tenant_id = ? AND s.deleted_flag = 0
                            GROUP BY s.store_name ORDER BY paid DESC
                            """, s, e, t));
            case "cashier.online" -> table("网络支付交易明细",
                    cols("pay_no:支付流水", "pay_type:类型", "amount:金额", "channel_trade_no:渠道单号", "paid_at:支付时间"),
                    jdbc.queryForList("""
                            SELECT pay_no, pay_type, amount, channel_trade_no, paid_at FROM trade_payment
                            WHERE tenant_id = ? AND business_date BETWEEN ? AND ? AND pay_type IN (2,3,4)
                            """ + store + " ORDER BY id DESC LIMIT 1000", t, s, e));
            case "cashier.reverse" -> table("反结账报表",
                    cols("order_no:订单号", "paid_amount:原实收", "created_at:下单时间", "status:状态"),
                    jdbc.queryForList("""
                            SELECT order_no, paid_amount, created_at, status FROM trade_order
                            WHERE tenant_id = ? AND business_date BETWEEN ? AND ? AND status = 8
                            """ + store + " ORDER BY id DESC", t, s, e));
            case "cashier.groupon" -> table("团购对账报表",
                    cols("voucher_code:券码", "platform:平台", "face_amount:面额", "verify_amount:核销金额",
                            "status:状态", "verify_at:核销时间"),
                    jdbc.queryForList("""
                            SELECT voucher_code, platform, face_amount, verify_amount, status, verify_at
                            FROM trade_groupon_voucher WHERE tenant_id = ? AND business_date BETWEEN ? AND ?
                            """ + store + " ORDER BY id DESC", t, s, e));
            case "business.shift" -> table("交班记录",
                    cols("shift_no:班次号", "business_date:营业日", "cashier_name:收银员", "order_count:单数",
                            "paid_amount:实收", "cash_should:应有现金", "cash_actual:实交现金", "cash_diff:差异"),
                    jdbc.queryForList("""
                            SELECT s.shift_no, s.business_date, u.real_name AS cashier_name, s.order_count,
                                   s.paid_amount, s.cash_should, s.cash_actual, s.cash_diff
                            FROM trade_shift s LEFT JOIN sys_user u ON u.id = s.cashier_id
                            WHERE s.tenant_id = ? AND s.business_date BETWEEN ? AND ?
                            """ + (sid > 0 ? " AND s.store_id = " + sid : "") + " ORDER BY s.id DESC", t, s, e));
            case "business.reservation" -> table("预订报表",
                    cols("reservation_no:预订号", "contact_name:联系人", "guest_count:人数", "reserve_at:到店时间",
                            "status:状态", "deposit_amount:订金"),
                    jdbc.queryForList("""
                            SELECT reservation_no, contact_name, guest_count, reserve_at, status, deposit_amount
                            FROM biz_reservation WHERE tenant_id = ? AND business_date BETWEEN ? AND ?
                            """ + store + " ORDER BY id DESC", t, s, e));
            case "business.flavor" -> table("做法统计报表",
                    cols("flavor_text:做法", "qty:数量", "amount:金额"),
                    jdbc.queryForList("""
                            SELECT i.flavor_text, SUM(i.qty) AS qty, SUM(i.net_amount) AS amount
                            FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                            WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ? AND i.flavor_text <> ''
                            """ + ost + " GROUP BY i.flavor_text ORDER BY qty DESC", t, s, e));
            case "business.o2o" -> table("O2O 外卖报表",
                    cols("platform_order_no:平台单号", "platform:平台", "goods_amount:商品金额", "payable_amount:应收",
                            "commission_amount:佣金", "order_status:状态"),
                    jdbc.queryForList("""
                            SELECT platform_order_no, platform, goods_amount, payable_amount, commission_amount, order_status
                            FROM trade_o2o_order WHERE tenant_id = ? AND business_date BETWEEN ? AND ?
                            """ + store + " ORDER BY id DESC", t, s, e));
            case "business.cancel" -> table("撤单报表",
                    cols("order_no:订单号", "table_name:桌台", "payable_amount:金额", "cancel_reason:撤单原因", "created_at:时间"),
                    jdbc.queryForList("""
                            SELECT order_no, table_name, payable_amount, cancel_reason, created_at FROM trade_order
                            WHERE tenant_id = ? AND business_date BETWEEN ? AND ? AND status = 6
                            """ + store + " ORDER BY id DESC", t, s, e));
            case "business.guest" -> table("客流报表",
                    cols("business_date:营业日", "guest_count:客流", "order_count:订单", "avg_guest:单均人数"),
                    jdbc.queryForList("""
                            SELECT business_date, SUM(guest_count) AS guest_count, COUNT(*) AS order_count,
                                   ROUND(AVG(guest_count),1) AS avg_guest
                            FROM trade_order WHERE tenant_id = ? AND business_date BETWEEN ? AND ? AND status IN (4,5)
                            """ + store + " GROUP BY business_date ORDER BY business_date", t, s, e));
            case "operation.dish-cost" -> table("菜品成本分析",
                    cols("dish_name:菜品", "sale_price:售价", "cost_price:成本", "gross_rate:毛利率", "sold_qty:销量"),
                    jdbc.queryForList("""
                            SELECT d.dish_name, d.sale_price, d.cost_price,
                                   CASE WHEN d.sale_price = 0 THEN 0 ELSE ROUND((d.sale_price-d.cost_price)/d.sale_price,4) END AS gross_rate,
                                   COALESCE((SELECT SUM(i.qty) FROM trade_order_item i JOIN trade_order o ON o.id=i.order_id
                                             WHERE i.dish_id = d.id AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)),0) AS sold_qty
                            FROM prod_dish d WHERE d.tenant_id = ? AND d.deleted_flag = 0 AND d.status = 1
                            ORDER BY sold_qty DESC LIMIT 300
                            """, s, e, t));
            case "operation.profit" -> table("利润统计分析",
                    cols("business_date:营业日", "paid:实收", "cost:成本", "profit:毛利", "gross_rate:毛利率"),
                    jdbc.queryForList("""
                            SELECT business_date, SUM(paid_amount) AS paid, SUM(cost_amount) AS cost,
                                   SUM(paid_amount - cost_amount) AS profit,
                                   CASE WHEN SUM(paid_amount)=0 THEN 0 ELSE ROUND(SUM(paid_amount-cost_amount)/SUM(paid_amount),4) END AS gross_rate
                            FROM trade_order WHERE tenant_id = ? AND business_date BETWEEN ? AND ? AND status IN (4,5)
                            """ + store + " GROUP BY business_date ORDER BY business_date", t, s, e));
            case "operation.promotion" -> table("促销活动统计",
                    cols("promotion_name:活动", "promotion_type:类型", "start_at:开始", "end_at:结束", "status:状态"),
                    jdbc.queryForList("""
                            SELECT promotion_name, promotion_type, start_at, end_at, status FROM mkt_promotion
                            WHERE tenant_id = ? AND deleted_flag = 0 ORDER BY id DESC
                            """, t));
            case "member.txn", "member.summary" -> table("会员交易明细",
                    cols("txn_no:流水号", "member_id:会员", "txn_type:类型", "amount:金额", "balance_after:余额", "created_at:时间"),
                    jdbc.queryForList("""
                            SELECT txn_no, member_id, txn_type, amount, balance_after, created_at FROM mem_wallet_txn
                            WHERE tenant_id = ? AND created_at >= ? AND created_at < ?
                            """ + store + " ORDER BY id DESC LIMIT 1000", t, s.atStartOfDay(), e.plusDays(1).atStartOfDay()));
            case "member.point" -> table("积分明细",
                    cols("txn_no:流水号", "member_id:会员", "txn_type:类型", "points:积分", "points_after:剩余", "created_at:时间"),
                    jdbc.queryForList("""
                            SELECT txn_no, member_id, txn_type, points, points_after, created_at FROM mem_point_txn
                            WHERE tenant_id = ? AND created_at >= ? AND created_at < ?
                            """ + store + " ORDER BY id DESC LIMIT 1000", t, s.atStartOfDay(), e.plusDays(1).atStartOfDay()));
            case "member.consume" -> table("会员消费明细",
                    cols("order_no:订单号", "member_card_no:会员卡", "paid_amount:实收", "checkout_at:结账时间"),
                    jdbc.queryForList("""
                            SELECT order_no, member_card_no, paid_amount, checkout_at FROM trade_order
                            WHERE tenant_id = ? AND business_date BETWEEN ? AND ? AND member_id > 0 AND status IN (4,5)
                            """ + store + " ORDER BY id DESC", t, s, e));
            case "inventory.stock" -> table("实时库存",
                    cols("material_name:原料", "warehouse_name:仓库", "qty:数量", "cost_price:成本价", "amount:金额"),
                    jdbc.queryForList("""
                            SELECT m.material_name, w.warehouse_name, s.qty, s.cost_price, s.amount
                            FROM inv_stock s LEFT JOIN inv_material m ON m.id = s.material_id
                            LEFT JOIN inv_warehouse w ON w.id = s.warehouse_id
                            WHERE s.tenant_id = ? """ + (sid > 0 ? " AND s.store_id = " + sid : "")
                            + " ORDER BY s.qty ASC", t));
            case "inventory.inout" -> table("出入库报表",
                    cols("created_at:时间", "material_id:原料", "txn_type:类型", "direction:方向", "qty:数量",
                            "qty_after:结存", "biz_no:关联单号"),
                    jdbc.queryForList("""
                            SELECT created_at, material_id, txn_type, direction, qty, qty_after, biz_no
                            FROM inv_stock_txn WHERE tenant_id = ? AND created_at >= ? AND created_at < ?
                            """ + store + " ORDER BY id DESC LIMIT 1000", t, s.atStartOfDay(), e.plusDays(1).atStartOfDay()));
            case "credit.report" -> table("企业挂账报表",
                    cols("bill_no:挂账单号", "corp_id:企业", "amount:挂账金额", "settled_amount:已结算", "status:状态", "bill_at:时间"),
                    jdbc.queryForList("""
                            SELECT bill_no, corp_id, amount, settled_amount, status, bill_at FROM trade_credit_bill
                            WHERE tenant_id = ? AND business_date BETWEEN ? AND ?
                            """ + store + " ORDER BY id DESC", t, s, e));
            case "o2o.reconcile", "o2o.exception" -> table("外卖对账",
                    cols("platform_order_no:平台单号", "platform:平台", "payable_amount:应收", "settle_amount:结算",
                            "reconcile_status:对账状态", "order_status:订单状态"),
                    jdbc.queryForList("""
                            SELECT platform_order_no, platform, payable_amount, settle_amount, reconcile_status, order_status
                            FROM trade_o2o_order WHERE tenant_id = ? AND business_date BETWEEN ? AND ?
                            """ + store + " ORDER BY id DESC", t, s, e));
            default -> table("报表", cols("info:说明"),
                    List.of(Map.of("info", "该报表已接入菜单与权限，数据口径将按迭代计划开放")));
        };
    }

    private Map<String, Object> table(String title, List<Map<String, String>> cols, List<Map<String, Object>> rows) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("title", title);
        out.put("columns", cols);
        out.put("rows", rows);
        out.put("total", rows.size());
        return out;
    }

    private List<Map<String, String>> cols(String... pairs) {
        List<Map<String, String>> list = new ArrayList<>();
        for (String p : pairs) {
            String[] kv = p.split(":", 2);
            Map<String, String> c = new LinkedHashMap<>();
            c.put("key", kv[0]);
            c.put("label", kv[1]);
            list.add(c);
        }
        return list;
    }

    private Map<String, Object> one(String sql, Object... args) {
        List<Map<String, Object>> list = jdbc.queryForList(sql, args);
        return list.isEmpty() ? new HashMap<>() : list.get(0);
    }

    private long oneLong(String sql, Object... args) {
        Long v = jdbc.queryForObject(sql, Long.class, args);
        return v == null ? 0 : v;
    }

    private BigDecimal d(Object v) {
        if (v == null) {
            return BigDecimal.ZERO;
        }
        if (v instanceof BigDecimal b) {
            return b;
        }
        return new BigDecimal(String.valueOf(v));
    }

    private long l(Object v) {
        return v == null ? 0 : ((Number) v).longValue();
    }
}

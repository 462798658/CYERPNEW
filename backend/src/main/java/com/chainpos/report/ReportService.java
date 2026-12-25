package com.chainpos.report;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.PermissionService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class ReportService {
    private final JdbcTemplate jdbc;
    private final PermissionService permissions;

    public ReportService(JdbcTemplate jdbc, PermissionService permissions) {
        this.jdbc = jdbc;
        this.permissions = permissions;
    }

    private Long storeFilter(Long requested) {
        if (requested != null && requested > 0) {
            if (!Ctx.hasStore(requested)) throw new BizException(403, "无权查看该门店");
            return requested;
        }
        if (Ctx.isPlatform()) return 0L;
        return Ctx.currentStoreId();
    }

    public Map<String, Object> dashboard(Long storeId) {
        if (!permissions.has("dashboard:view")) throw new BizException(403, "无权限：dashboard:view");
        Long sid = storeFilter(storeId);
        LocalDate today = LocalDate.now();
        String storeCond = sid != null && sid > 0 ? " AND store_id = " + sid : "";
        String orderBase = " FROM trade_order WHERE tenant_id = " + Ctx.tenantId()
                + " AND business_date = ? AND status IN (4,5)" + storeCond;

        Map<String, Object> kpiRow = jdbc.queryForMap("SELECT COUNT(*) AS cnt, "
                + "COALESCE(SUM(paid_amount + credit_amount),0) AS revenue, "
                + "COALESCE(SUM(cost_amount),0) AS cost, "
                + "COALESCE(SUM(refund_amount),0) AS refund" + orderBase, today);
        long orders = SqlUtil.longOf(kpiRow.get("cnt"));
        BigDecimal revenue = SqlUtil.dec(kpiRow.get("revenue"), BigDecimal.ZERO);
        BigDecimal cost = SqlUtil.dec(kpiRow.get("cost"), BigDecimal.ZERO);
        BigDecimal avgPrice = orders == 0 ? BigDecimal.ZERO
                : revenue.divide(BigDecimal.valueOf(orders), 2, java.math.RoundingMode.HALF_UP);
        Long refundCount = jdbc.queryForObject("SELECT COUNT(*) FROM trade_refund WHERE tenant_id = ? AND business_date = ?"
                + (sid > 0 ? " AND store_id = " + sid : ""), Long.class, Ctx.tenantId(), today);
        Map<String, Object> memberRow = jdbc.queryForMap("SELECT COALESCE(SUM(paid_amount + credit_amount),0) AS amount"
                + orderBase + " AND member_id > 0", today);
        Long totalTables = sid > 0 ? jdbc.queryForObject("SELECT COUNT(*) FROM biz_table WHERE store_id = ?", Long.class, sid) : 0L;
        Long occupied = sid > 0 ? jdbc.queryForObject(
                "SELECT COUNT(*) FROM biz_table WHERE store_id = ? AND status = 2", Long.class, sid) : 0L;

        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("revenue", revenue);
        kpi.put("orders", orders);
        kpi.put("avgPrice", avgPrice);
        kpi.put("grossProfit", revenue.subtract(cost));
        kpi.put("refundCount", refundCount == null ? 0 : refundCount);
        kpi.put("refundAmount", kpiRow.get("refund"));
        kpi.put("memberConsume", memberRow.get("amount"));
        kpi.put("openTables", occupied);
        kpi.put("totalTables", totalTables);
        double turnover = totalTables == 0 ? 0 : Math.round(orders * 100.0 / totalTables) / 100.0;
        kpi.put("tableTurnover", turnover);

        List<Map<String, Object>> payments = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT p.pay_type, p.method_code, COALESCE(SUM(p.amount),0) AS amount, COUNT(*) AS cnt
                FROM trade_payment p JOIN trade_order o ON o.id = p.order_id
                WHERE p.tenant_id = ? AND p.business_date = ? AND p.status = 1
                """ + (sid > 0 ? " AND p.store_id = " + sid : "")
                + " GROUP BY p.pay_type, p.method_code ORDER BY amount DESC", Ctx.tenantId(), today)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("payType", SqlUtil.intOf(r.get("pay_type"), 1));
            m.put("methodCode", r.get("method_code"));
            m.put("methodName", methodName(SqlUtil.str(r.get("method_code")), SqlUtil.intOf(r.get("pay_type"), 1)));
            m.put("amount", r.get("amount"));
            m.put("cnt", r.get("cnt"));
            payments.add(m);
        }

        List<Map<String, Object>> hourly = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT EXTRACT(HOUR FROM checkout_at) AS h, COALESCE(SUM(paid_amount + credit_amount),0) AS amount, COUNT(*) AS orders
                FROM trade_order WHERE tenant_id = ? AND business_date = ? AND status IN (4,5)
                """ + storeCond + " AND checkout_at IS NOT NULL GROUP BY EXTRACT(HOUR FROM checkout_at) ORDER BY h",
                Ctx.tenantId(), today)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("hour", SqlUtil.intOf(r.get("h"), 0));
            m.put("amount", r.get("amount"));
            m.put("orders", r.get("orders"));
            hourly.add(m);
        }

        List<Map<String, Object>> trend = new ArrayList<>();
        LocalDate start = today.minusDays(29);
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT business_date AS d, COALESCE(SUM(paid_amount + credit_amount),0) AS amount, COUNT(*) AS orders
                FROM trade_order WHERE tenant_id = ? AND business_date BETWEEN ? AND ? AND status IN (4,5)
                """ + storeCond + " GROUP BY business_date ORDER BY business_date", Ctx.tenantId(), start, today)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", String.valueOf(r.get("d")));
            m.put("amount", r.get("amount"));
            long cnt = SqlUtil.longOf(r.get("orders"));
            BigDecimal amount = SqlUtil.dec(r.get("amount"), BigDecimal.ZERO);
            m.put("orders", cnt);
            m.put("avgPrice", cnt == 0 ? 0 : amount.divide(BigDecimal.valueOf(cnt), 2, java.math.RoundingMode.HALF_UP));
            trend.add(m);
        }

        List<Map<String, Object>> categories = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT COALESCE(c.category_name,'其他') AS category_name, COALESCE(SUM(i.net_amount),0) AS amount, COALESCE(SUM(i.qty),0) AS qty
                FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                LEFT JOIN prod_category c ON c.id = i.category_id
                WHERE o.tenant_id = ? AND o.business_date = ? AND o.status IN (4,5)
                """ + (sid > 0 ? " AND o.store_id = " + sid : "") + " GROUP BY c.category_name ORDER BY amount DESC",
                Ctx.tenantId(), today)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", r.get("category_name"));
            m.put("amount", r.get("amount"));
            m.put("qty", r.get("qty"));
            categories.add(m);
        }

        List<Map<String, Object>> topDishes = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT i.dish_name, COALESCE(SUM(i.qty),0) AS qty, COALESCE(SUM(i.net_amount),0) AS amount
                FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                WHERE o.tenant_id = ? AND o.business_date = ? AND o.status IN (4,5)
                """ + (sid > 0 ? " AND o.store_id = " + sid : "")
                + " GROUP BY i.dish_name ORDER BY qty DESC LIMIT 10", Ctx.tenantId(), today)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", r.get("dish_name"));
            m.put("qty", r.get("qty"));
            m.put("amount", r.get("amount"));
            topDishes.add(m);
        }

        List<Map<String, Object>> stores = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT o.store_id, s.store_name, COALESCE(SUM(o.paid_amount + o.credit_amount),0) AS amount, COUNT(*) AS orders
                FROM trade_order o LEFT JOIN sys_store s ON s.id = o.store_id
                WHERE o.tenant_id = ? AND o.business_date = ? AND o.status IN (4,5)
                """ + (sid > 0 ? " AND o.store_id = " + sid : "")
                + " GROUP BY o.store_id, s.store_name ORDER BY amount DESC", Ctx.tenantId(), today)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(r.get("store_id")));
            m.put("name", r.get("store_name"));
            m.put("amount", r.get("amount"));
            m.put("orders", r.get("orders"));
            stores.add(m);
        }

        List<Map<String, Object>> marketing = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT promotion_name, promotion_type, status FROM mkt_promotion
                WHERE tenant_id = ? AND deleted_flag = 0 AND status = 1 ORDER BY id DESC LIMIT 5
                """, Ctx.tenantId())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", r.get("promotion_name"));
            m.put("promotionType", SqlUtil.intOf(r.get("promotion_type"), 1));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            marketing.add(m);
        }

        List<Map<String, Object>> alerts = new ArrayList<>();
        Long lowStock = sid > 0 ? jdbc.queryForObject("""
                SELECT COUNT(*) FROM inv_stock s JOIN inv_material m ON m.id = s.material_id
                WHERE s.store_id = ? AND s.qty <= m.safety_qty
                """, Long.class, sid) : 0L;
        if (lowStock != null && lowStock > 0) {
            alerts.add(Map.of("type", "stock", "level", "warning", "message", lowStock + " 项原料低于安全库存"));
        }
        Long dayClose = sid > 0 ? jdbc.queryForObject("""
                SELECT COUNT(*) FROM fin_day_close WHERE store_id = ? AND business_date = ?
                """, Long.class, sid, today.minusDays(1)) : 0L;
        if (sid > 0 && (dayClose == null || dayClose == 0)) {
            alerts.add(Map.of("type", "dayclose", "level", "warning", "message", "昨日日结尚未生成"));
        }
        if (occupied != null && occupied > 0) {
            alerts.add(Map.of("type", "table", "level", "info", "message", "当前有 " + occupied + " 桌在开"));
        }

        Map<String, Object> tables = new LinkedHashMap<>();
        tables.put("total", totalTables);
        tables.put("occupied", occupied);
        tables.put("free", (totalTables == null ? 0 : totalTables) - (occupied == null ? 0 : occupied));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("businessDate", today.toString());
        out.put("kpi", kpi);
        out.put("payments", payments);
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

    private String methodName(String code, int payType) {
        return switch (code) {
            case "CASH" -> "现金";
            case "WECHAT" -> "微信支付";
            case "ALIPAY" -> "支付宝";
            case "BANK" -> "银行卡";
            case "MEMBER" -> "会员储值";
            case "CREDIT" -> "企业挂账";
            default -> switch (payType) {
                case 1 -> "现金";
                case 2 -> "微信支付";
                case 3 -> "支付宝";
                case 4 -> "银行卡";
                case 5 -> "会员储值";
                case 6 -> "企业挂账";
                default -> "其他";
            };
        };
    }

    public Map<String, Object> report(String code, String startStr, String endStr, Long storeId) {
        String perm = switch (code) {
            case "sales.dish-detail" -> "report:sales:dish-detail";
            case "sales.category" -> "report:sales:category";
            case "cashier.payment" -> "report:cashier:payment";
            case "cashier.store" -> "report:cashier:store-business";
            case "business.shift" -> "report:business:shift";
            case "business.guest" -> "report:business:guest";
            case "operation.dish-cost" -> "report:operation:dish-cost";
            case "inventory.stock" -> "report:inventory:stock";
            case "member.txn" -> "report:member:txn-detail";
            case "credit.report" -> "report:credit:view";
            case "o2o.reconcile" -> "report:business:o2o";
            default -> "report:view";
        };
        if (!permissions.has(perm)) throw new BizException(403, "无权限：" + perm);
        Long sid = storeFilter(storeId);
        LocalDate end = endStr == null || endStr.isBlank() ? LocalDate.now() : LocalDate.parse(endStr.substring(0, 10));
        LocalDate start = startStr == null || startStr.isBlank() ? end.minusDays(6) : LocalDate.parse(startStr.substring(0, 10));
        String sc = sid != null && sid > 0 ? " AND o.store_id = " + sid : "";

        String title;
        List<Map<String, Object>> columns = new ArrayList<>();
        List<Map<String, Object>> rows;
        switch (code) {
            case "sales.dish-detail" -> {
                title = "菜品销售明细";
                columns = cols("营业日:businessDate", "订单号:orderNo", "桌台:tableName", "菜品:dishName",
                        "数量:qty", "金额:amount", "实收:netAmount", "成本:costAmount");
                rows = SqlUtil.camelRows(jdbc.queryForList("""
                        SELECT o.business_date, o.order_no, o.table_name, i.dish_name, i.qty, i.amount, i.net_amount, i.cost_amount
                        FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                        WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)
                        """ + sc + " ORDER BY o.business_date DESC, i.id DESC LIMIT 2000", Ctx.tenantId(), start, end));
            }
            case "sales.category" -> {
                title = "品类销售汇总";
                columns = cols("品类:categoryName", "数量:qty", "销售额:amount", "实收:netAmount",
                        "成本:costAmount", "毛利:grossProfit");
                rows = SqlUtil.camelRows(jdbc.queryForList("""
                        SELECT COALESCE(c.category_name,'其他') AS category_name, COALESCE(SUM(i.qty),0) AS qty,
                               COALESCE(SUM(i.amount),0) AS amount, COALESCE(SUM(i.net_amount),0) AS net_amount,
                               COALESCE(SUM(i.cost_amount),0) AS cost_amount,
                               COALESCE(SUM(i.net_amount - i.cost_amount),0) AS gross_profit
                        FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                        LEFT JOIN prod_category c ON c.id = i.category_id
                        WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)
                        """ + sc + " GROUP BY c.category_name ORDER BY amount DESC", Ctx.tenantId(), start, end));
            }
            case "cashier.payment" -> {
                title = "付款方式汇总";
                columns = cols("支付方式:methodName", "笔数:cnt", "金额:amount");
                List<Map<String, Object>> raw = jdbc.queryForList("""
                        SELECT p.method_code, p.pay_type, COALESCE(SUM(p.amount),0) AS amount, COUNT(*) AS cnt
                        FROM trade_payment p JOIN trade_order o ON o.id = p.order_id
                        WHERE p.tenant_id = ? AND p.business_date BETWEEN ? AND ? AND p.status = 1
                        """ + (sid > 0 ? " AND p.store_id = " + sid : "")
                        + " GROUP BY p.method_code, p.pay_type ORDER BY amount DESC", Ctx.tenantId(), start, end);
                rows = new ArrayList<>();
                for (Map<String, Object> r : raw) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("methodName", methodName(SqlUtil.str(r.get("method_code")), SqlUtil.intOf(r.get("pay_type"), 1)));
                    m.put("cnt", r.get("cnt"));
                    m.put("amount", r.get("amount"));
                    rows.add(m);
                }
            }
            case "cashier.store" -> {
                title = "门店销售汇总";
                columns = cols("门店:storeName", "订单数:orders", "营业额:amount", "客单价:avgPrice", "退款:refund");
                List<Map<String, Object>> raw = jdbc.queryForList("""
                        SELECT o.store_id, s.store_name, COUNT(*) AS orders,
                               COALESCE(SUM(o.paid_amount + o.credit_amount),0) AS amount,
                               COALESCE(SUM(o.refund_amount),0) AS refund
                        FROM trade_order o LEFT JOIN sys_store s ON s.id = o.store_id
                        WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)
                        """ + sc + " GROUP BY o.store_id, s.store_name ORDER BY amount DESC", Ctx.tenantId(), start, end);
                rows = new ArrayList<>();
                for (Map<String, Object> r : raw) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("storeName", r.get("store_name"));
                    m.put("orders", r.get("orders"));
                    m.put("amount", r.get("amount"));
                    long cnt = SqlUtil.longOf(r.get("orders"));
                    m.put("avgPrice", cnt == 0 ? 0 : SqlUtil.dec(r.get("amount"), BigDecimal.ZERO)
                            .divide(BigDecimal.valueOf(cnt), 2, java.math.RoundingMode.HALF_UP));
                    m.put("refund", r.get("refund"));
                    rows.add(m);
                }
            }
            case "business.shift" -> {
                title = "交班报表";
                columns = cols("班次号:shiftNo", "收银员:cashierName", "开始时间:startAt", "结束时间:endAt",
                        "订单数:orderCount", "实收:paidAmount", "现金应缴:cashShould", "现金实缴:cashActual", "差异:cashDiff");
                rows = SqlUtil.camelRows(jdbc.queryForList("""
                        SELECT s.shift_no, u.real_name AS cashier_name, s.start_at, s.end_at, s.order_count,
                               s.paid_amount, s.cash_should, s.cash_actual, s.cash_diff
                        FROM trade_shift s LEFT JOIN sys_user u ON u.id = s.cashier_id
                        WHERE s.tenant_id = ? AND s.business_date BETWEEN ? AND ?
                        """ + (sid > 0 ? " AND s.store_id = " + sid : "") + " ORDER BY s.id DESC",
                        Ctx.tenantId(), start, end));
            }
            case "business.guest" -> {
                title = "客流报表";
                columns = cols("营业日:businessDate", "订单数:orders", "客流:guests", "营业额:amount", "人均消费:avgGuest");
                List<Map<String, Object>> raw = jdbc.queryForList("""
                        SELECT business_date, COUNT(*) AS orders, COALESCE(SUM(guest_count),0) AS guests,
                               COALESCE(SUM(paid_amount + credit_amount),0) AS amount
                        FROM trade_order WHERE tenant_id = ? AND business_date BETWEEN ? AND ? AND status IN (4,5)
                        """ + (sid > 0 ? " AND store_id = " + sid : "")
                        + " GROUP BY business_date ORDER BY business_date", Ctx.tenantId(), start, end);
                rows = new ArrayList<>();
                for (Map<String, Object> r : raw) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("businessDate", String.valueOf(r.get("business_date")));
                    m.put("orders", r.get("orders"));
                    m.put("guests", r.get("guests"));
                    m.put("amount", r.get("amount"));
                    long guests = SqlUtil.longOf(r.get("guests"));
                    m.put("avgGuest", guests == 0 ? 0 : SqlUtil.dec(r.get("amount"), BigDecimal.ZERO)
                            .divide(BigDecimal.valueOf(guests), 2, java.math.RoundingMode.HALF_UP));
                    rows.add(m);
                }
            }
            case "operation.dish-cost" -> {
                title = "菜品成本分析";
                columns = cols("菜品:dishName", "销量:qty", "销售额:amount", "成本:costAmount",
                        "毛利:grossProfit", "毛利率:grossRate");
                List<Map<String, Object>> raw = jdbc.queryForList("""
                        SELECT i.dish_name, COALESCE(SUM(i.qty),0) AS qty, COALESCE(SUM(i.net_amount),0) AS amount,
                               COALESCE(SUM(i.cost_amount),0) AS cost_amount
                        FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id
                        WHERE o.tenant_id = ? AND o.business_date BETWEEN ? AND ? AND o.status IN (4,5)
                        """ + sc + " GROUP BY i.dish_name ORDER BY amount DESC", Ctx.tenantId(), start, end);
                rows = new ArrayList<>();
                for (Map<String, Object> r : raw) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    BigDecimal amount = SqlUtil.dec(r.get("amount"), BigDecimal.ZERO);
                    BigDecimal cost = SqlUtil.dec(r.get("cost_amount"), BigDecimal.ZERO);
                    m.put("dishName", r.get("dish_name"));
                    m.put("qty", r.get("qty"));
                    m.put("amount", amount);
                    m.put("costAmount", cost);
                    m.put("grossProfit", amount.subtract(cost));
                    m.put("grossRate", amount.signum() == 0 ? 0
                            : amount.subtract(cost).divide(amount, 4, java.math.RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100)).setScale(2, java.math.RoundingMode.HALF_UP));
                    rows.add(m);
                }
            }
            case "inventory.stock" -> {
                title = "实时库存报表";
                columns = cols("原料:materialName", "仓库:warehouseName", "数量:qty", "成本价:costPrice",
                        "库存金额:amount", "安全库存:safetyQty", "状态:statusText");
                List<Map<String, Object>> raw = jdbc.queryForList("""
                        SELECT m.material_name, w.warehouse_name, s.qty, s.cost_price, s.amount, m.safety_qty
                        FROM inv_stock s JOIN inv_material m ON m.id = s.material_id
                        LEFT JOIN inv_warehouse w ON w.id = s.warehouse_id
                        WHERE s.tenant_id = ? AND s.store_id = ?
                        ORDER BY m.material_name
                        """, Ctx.tenantId(), sid > 0 ? sid : Ctx.currentStoreId());
                rows = new ArrayList<>();
                for (Map<String, Object> r : raw) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("materialName", r.get("material_name"));
                    m.put("warehouseName", r.get("warehouse_name"));
                    m.put("qty", r.get("qty"));
                    m.put("costPrice", r.get("cost_price"));
                    m.put("amount", r.get("amount"));
                    m.put("safetyQty", r.get("safety_qty"));
                    m.put("statusText", SqlUtil.dec(r.get("qty"), BigDecimal.ZERO)
                            .compareTo(SqlUtil.dec(r.get("safety_qty"), BigDecimal.ZERO)) <= 0 ? "预警" : "正常");
                    rows.add(m);
                }
            }
            case "member.txn" -> {
                title = "会员交易明细";
                columns = cols("会员:memberName", "类型:txnType", "金额:amount", "赠送:giftAmount",
                        "余额:balanceAfter", "备注:remark", "时间:createdAt");
                rows = SqlUtil.camelRows(jdbc.queryForList("""
                        SELECT m.member_name, t.txn_type, t.amount, t.gift_amount, t.balance_after, t.remark, t.created_at
                        FROM mem_wallet_txn t JOIN mem_member m ON m.id = t.member_id
                        WHERE t.tenant_id = ? AND t.created_at >= ? AND t.created_at <= ?
                        ORDER BY t.id DESC LIMIT 2000
                        """, Ctx.tenantId(), start.atStartOfDay(), end.plusDays(1).atStartOfDay()));
            }
            case "credit.report" -> {
                title = "企业挂账报表";
                columns = cols("营业日:businessDate", "企业:corpName", "订单号:orderNo", "挂账金额:amount",
                        "已结算:settledAmount", "签单人:signerName", "状态:statusText");
                List<Map<String, Object>> raw = jdbc.queryForList("""
                        SELECT b.business_date, c.corp_name, o.order_no, b.amount, b.settled_amount, b.signer_name, b.status
                        FROM trade_credit_bill b LEFT JOIN trade_credit_corp c ON c.id = b.corp_id
                        LEFT JOIN trade_order o ON o.id = b.order_id
                        WHERE b.tenant_id = ? AND b.business_date BETWEEN ? AND ?
                        """ + (sid > 0 ? " AND b.store_id = " + sid : "") + " ORDER BY b.id DESC",
                        Ctx.tenantId(), start, end);
                rows = new ArrayList<>();
                for (Map<String, Object> r : raw) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("businessDate", String.valueOf(r.get("business_date")));
                    m.put("corpName", r.get("corp_name"));
                    m.put("orderNo", r.get("order_no"));
                    m.put("amount", r.get("amount"));
                    m.put("settledAmount", r.get("settled_amount"));
                    m.put("signerName", r.get("signer_name"));
                    m.put("statusText", SqlUtil.intOf(r.get("status"), 1) == 3 ? "已结清" : "待结算");
                    rows.add(m);
                }
            }
            case "o2o.reconcile" -> {
                title = "外卖对账报表";
                columns = cols("平台:platformName", "订单数:orders", "商品金额:goodsAmount", "平台佣金:commission",
                        "顾客实付:payableAmount", "预计结算:settleAmount");
                List<Map<String, Object>> raw = jdbc.queryForList("""
                        SELECT platform, COUNT(*) AS orders, COALESCE(SUM(goods_amount),0) AS goods_amount,
                               COALESCE(SUM(commission_amount),0) AS commission,
                               COALESCE(SUM(payable_amount),0) AS payable_amount,
                               COALESCE(SUM(payable_amount - commission_amount),0) AS settle_amount
                        FROM trade_o2o_order WHERE tenant_id = ? AND business_date BETWEEN ? AND ?
                        """ + (sid > 0 ? " AND store_id = " + sid : "") + " GROUP BY platform",
                        Ctx.tenantId(), start, end);
                rows = new ArrayList<>();
                for (Map<String, Object> r : raw) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    String p = SqlUtil.str(r.get("platform"));
                    m.put("platformName", switch (p) {
                        case "MEITUAN" -> "美团";
                        case "ELEME" -> "饿了么";
                        case "DOUYIN" -> "抖音";
                        default -> p;
                    });
                    m.put("orders", r.get("orders"));
                    m.put("goodsAmount", r.get("goods_amount"));
                    m.put("commission", r.get("commission"));
                    m.put("payableAmount", r.get("payable_amount"));
                    m.put("settleAmount", r.get("settle_amount"));
                    rows.add(m);
                }
            }
            default -> throw new BizException("报表不存在：" + code);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("title", title);
        out.put("columns", columns);
        out.put("rows", rows);
        out.put("total", rows.size());
        out.put("start", start.toString());
        out.put("end", end.toString());
        return out;
    }

    private List<Map<String, Object>> cols(String... defs) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (String d : defs) {
            String[] parts = d.split(":");
            list.add(new LinkedHashMap<>(Map.of("key", parts[1], "label", parts[0])));
        }
        return list;
    }
}

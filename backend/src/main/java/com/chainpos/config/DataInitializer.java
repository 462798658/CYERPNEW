package com.chainpos.config;

import com.chainpos.auth.AuthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 启动初始化：菜单树、角色授权、演示密码加密、演示交易数据。
 * 仅演示环境使用；生产由平台开通流程与运维脚本完成。
 */
@Component
public class DataInitializer implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json = new ObjectMapper();

    public DataInitializer(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        seedMenus();
        assignRoleMenus();
        encryptPasswords();
        seedShift();
        seedOrders();
    }

    private void seedMenus() throws Exception {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_menu", Long.class);
        if (count != null && count > 0) {
            return;
        }
        JsonNode root = json.readTree(new ClassPathResource("seed/menus.json").getInputStream());
        List<Object[]> rows = new ArrayList<>();
        for (String tree : List.of("hq", "store")) {
            for (JsonNode m : root.get(tree)) {
                rows.add(new Object[]{
                        m.get("id").asLong(), m.get("parentId").asLong(), m.get("name").asText(),
                        m.get("type").asInt(), m.path("perm").asText(""), m.path("path").asText(""),
                        m.path("component").asText(""), m.path("icon").asText(""),
                        m.get("clientType").asInt(), m.get("platformOnly").asInt(),
                        m.get("sort").asInt()
                });
            }
        }
        jdbc.batchUpdate("""
                INSERT INTO sys_menu (id, tenant_id, parent_id, menu_name, menu_type, permission_code,
                                      route_path, component, icon, client_type, platform_only, visible, keep_alive, sort, status)
                VALUES (?, 0, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, 0, ?, 1)
                """, rows);
        System.out.println("[Init] 已初始化菜单 " + rows.size() + " 条");
    }

    private void assignRoleMenus() throws Exception {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_role_menu", Long.class);
        if (count != null && count > 0) {
            return;
        }
        JsonNode root = json.readTree(new ClassPathResource("seed/menus.json").getInputStream());
        List<JsonNode> hq = new ArrayList<>();
        root.get("hq").forEach(hq::add);
        List<JsonNode> store = new ArrayList<>();
        root.get("store").forEach(store::add);
        List<Map<String, Object>> roles = jdbc.queryForList(
                "SELECT id, tenant_id, role_code, role_type FROM sys_role WHERE deleted_flag = 0");
        List<Object[]> links = new ArrayList<>();
        long id = 8_000_000L;
        for (Map<String, Object> role : roles) {
            String code = String.valueOf(role.get("role_code"));
            long roleId = ((Number) role.get("id")).longValue();
            long tenantId = ((Number) role.get("tenant_id")).longValue();
            boolean platform = "PLATFORM_ADMIN".equals(code);
            List<JsonNode> menus = code.equals("STORE_MANAGER") || code.equals("CASHIER") || code.equals("WAREHOUSE")
                    ? store : hq;
            for (JsonNode m : menus) {
                if (!platform && m.get("platformOnly").asInt() == 1) {
                    continue;
                }
                String path = m.get("path").asText("");
                if ("CASHIER".equals(code)) {
                    if (path.startsWith("/system") || path.startsWith("/inventory") || path.startsWith("/credit")
                            || path.startsWith("/basic/business") || path.startsWith("/basic/dish")
                            || path.startsWith("/basic/table")) {
                        continue;
                    }
                }
                if ("WAREHOUSE".equals(code)) {
                    if (!path.startsWith("/inventory") && !path.startsWith("/dashboard")) {
                        continue;
                    }
                }
                if ("FINANCE".equals(code) && path.startsWith("/system")) {
                    continue;
                }
                links.add(new Object[]{id++, tenantId, roleId, m.get("id").asLong()});
            }
        }
        jdbc.batchUpdate("""
                INSERT INTO sys_role_menu (id, tenant_id, role_id, menu_id, created_at)
                VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)
                """, links);
        System.out.println("[Init] 已初始化角色授权 " + links.size() + " 条");
    }

    private void encryptPasswords() {
        List<Map<String, Object>> users = jdbc.queryForList(
                "SELECT id, password_hash FROM sys_user WHERE password_hash LIKE '{plain}%'");
        for (Map<String, Object> u : users) {
            String raw = String.valueOf(u.get("password_hash")).replace("{plain}", "");
            jdbc.update("UPDATE sys_user SET password_hash = ? WHERE id = ?",
                    AuthService.ENCODER.encode(raw), u.get("id"));
        }
    }

    private void seedShift() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM trade_shift", Long.class);
        if (count != null && count > 0) {
            return;
        }
        jdbc.update("""
                INSERT INTO trade_shift (id, tenant_id, store_id, shift_no, business_date, shift_name,
                                         cashier_id, start_at, status, order_count, order_amount, paid_amount,
                                         refund_amount, credit_amount, cash_should, cash_actual, cash_diff, opening_balance)
                VALUES (700001, 1001, 101, 'S101-DEMO', CURRENT_DATE, '早班', 112,
                        DATEADD('HOUR', -6, CURRENT_TIMESTAMP), 0, 0, 0, 0, 0, 0, 500, 0, 0, 500)
                """);
    }

    private void seedOrders() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM trade_order", Long.class);
        if (count != null && count > 0) {
            return;
        }
        Random random = new Random(20261213L);
        long idSeq = 7_100_000L;
        List<Map<String, Object>> stores = jdbc.queryForList(
                "SELECT id, tenant_id, store_name FROM sys_store WHERE deleted_flag = 0 ORDER BY id");
        for (Map<String, Object> store : stores) {
            long storeId = ((Number) store.get("id")).longValue();
            long tenantId = ((Number) store.get("tenant_id")).longValue();
            List<Map<String, Object>> dishes = jdbc.queryForList("""
                    SELECT d.id, d.dish_name, d.category_id, d.sale_price, d.cost_price
                    FROM prod_store_dish sd JOIN prod_dish d ON d.id = sd.dish_id
                    WHERE sd.store_id = ? AND sd.sale_status = 1 ORDER BY d.id
                    """, storeId);
            if (dishes.isEmpty()) {
                continue;
            }
            List<Map<String, Object>> tables = jdbc.queryForList(
                    "SELECT id, table_name FROM biz_table WHERE store_id = ? ORDER BY id", storeId);
            List<Long> members = jdbc.queryForList(
                    "SELECT id FROM mem_member WHERE store_id = ? AND status = 1", Long.class, storeId);
            for (int dayOffset = 6; dayOffset >= 0; dayOffset--) {
                LocalDate date = LocalDate.now().minusDays(dayOffset);
                int orders = dayOffset == 0 ? 14 : 8 + random.nextInt(7);
                for (int n = 0; n < orders; n++) {
                    long orderId = idSeq++;
                    int hour = dayOffset == 0
                            ? Math.min(LocalDateTime.now().getHour(), 10 + random.nextInt(12))
                            : 10 + random.nextInt(12);
                    LocalDateTime time = date.atTime(Math.max(10, hour), random.nextInt(60), random.nextInt(60));
                    boolean memberOrder = !members.isEmpty() && random.nextInt(10) < 3;
                    Long memberId = memberOrder ? members.get(random.nextInt(members.size())) : 0L;
                    int type = random.nextInt(20) == 0 ? 3 : (random.nextInt(10) == 0 ? 2 : 1);
                    Long tableId = tables.isEmpty() ? 0L : ((Number) tables.get(random.nextInt(tables.size())).get("id")).longValue();
                    String tableName = tables.stream().filter(t -> ((Number) t.get("id")).longValue() == tableId)
                            .map(t -> String.valueOf(t.get("table_name"))).findFirst().orElse("");
                    int lineCount = 2 + random.nextInt(3);
                    BigDecimal original = BigDecimal.ZERO;
                    BigDecimal cost = BigDecimal.ZERO;
                    List<Object[]> items = new ArrayList<>();
                    Set<Long> used = new HashSet<>();
                    for (int line = 0; line < lineCount; line++) {
                        Map<String, Object> dish = dishes.get(random.nextInt(dishes.size()));
                        long dishId = ((Number) dish.get("id")).longValue();
                        if (!used.add(dishId)) {
                            continue;
                        }
                        int qty = 1 + random.nextInt(2);
                        BigDecimal price = new BigDecimal(String.valueOf(dish.get("sale_price")));
                        BigDecimal costPrice = new BigDecimal(String.valueOf(dish.get("cost_price")));
                        BigDecimal amount = price.multiply(BigDecimal.valueOf(qty));
                        original = original.add(amount);
                        cost = cost.add(costPrice.multiply(BigDecimal.valueOf(qty)));
                        items.add(new Object[]{idSeq++, tenantId, storeId, orderId, date, line + 1,
                                dishId, dish.get("dish_name"), dish.get("category_id"), qty,
                                price, amount, costPrice, costPrice.multiply(BigDecimal.valueOf(qty))});
                    }
                    BigDecimal discount = (n % 7 == 0 && original.compareTo(new BigDecimal("30")) > 0)
                            ? original.multiply(new BigDecimal("0.05")).setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    BigDecimal payable = original.subtract(discount).setScale(2, RoundingMode.HALF_UP);
                    long cashier = storeId == 201 ? 212 : 112;
                    jdbc.update("""
                            INSERT INTO trade_order (id, tenant_id, store_id, business_date, order_no, order_type, channel,
                                table_id, table_name, member_id, guest_count, status, original_amount, discount_amount,
                                payable_amount, paid_amount, cost_amount, gross_profit, cashier_id, shift_id,
                                checkout_at, created_at, settlement_status)
                            VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?, ?, ?, 4, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, 1)
                            """, orderId, tenantId, storeId, date, "D" + storeId + date.toString().replace("-", "") + orderId % 100000,
                            type, tableId, tableName, memberId, 1 + random.nextInt(4), original, discount,
                            payable, payable, cost.setScale(2, RoundingMode.HALF_UP),
                            payable.subtract(cost).setScale(2, RoundingMode.HALF_UP), cashier, time, time);
                    for (Object[] it : items) {
                        jdbc.update("""
                                INSERT INTO trade_order_item (id, tenant_id, store_id, order_id, business_date, item_no,
                                    dish_id, dish_name, category_id, qty, original_price, sale_price, original_amount,
                                    net_amount, cost_price, cost_amount, status, kitchen_status, sort)
                                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 3, ?)
                                """, it[0], it[1], it[2], it[3], it[4], it[5], it[6], it[7], it[8], it[9],
                                it[10], it[10], it[11], it[11], it[12], it[13], it[5]);
                    }
                    int payType = memberId > 0 && random.nextBoolean() ? 5
                            : (random.nextInt(3) == 0 ? 1 : (random.nextBoolean() ? 2 : 3));
                    String method = switch (payType) {
                        case 1 -> "CASH";
                        case 2 -> "WECHAT";
                        case 3 -> "ALIPAY";
                        default -> "MEMBER";
                    };
                    jdbc.update("""
                            INSERT INTO trade_payment (id, tenant_id, store_id, business_date, pay_no, order_id,
                                method_code, pay_type, amount, received_amount, status, cashier_id, shift_id, paid_at, created_at)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, 0, ?, ?)
                            """, idSeq++, tenantId, storeId, date, "P" + orderId, orderId, method, payType,
                            payable, payable, cashier, time, time);
                }
            }
            // 今日在开桌台（用于收银台演示）
            if (storeId == 101) {
                List<Long> openTables = jdbc.queryForList(
                        "SELECT id FROM biz_table WHERE store_id = 101 ORDER BY id LIMIT 2", Long.class);
                for (int i = 0; i < openTables.size(); i++) {
                    long tableId = openTables.get(i);
                    long sessionId = 7_200_000L + i;
                    long orderId = 7_300_000L + i;
                    Map<String, Object> dish = dishes.get(i % dishes.size());
                    BigDecimal price = new BigDecimal(String.valueOf(dish.get("sale_price")));
                    BigDecimal cost = new BigDecimal(String.valueOf(dish.get("cost_price")));
                    BigDecimal amount = price.multiply(BigDecimal.valueOf(2));
                    jdbc.update("""
                            INSERT INTO biz_table_session (id, tenant_id, store_id, table_id, session_no, business_date,
                                status, guest_count, order_id, order_count, total_amount, paid_amount, open_at, open_by, source)
                            VALUES (?, 1001, 101, ?, ?, CURRENT_DATE, 2, ?, ?, 1, ?, 0, DATEADD('MINUTE', -40, CURRENT_TIMESTAMP), 112, 1)
                            """, sessionId, tableId, "T" + sessionId, 2 + i * 2, orderId, amount);
                    jdbc.update("""
                            INSERT INTO trade_order (id, tenant_id, store_id, business_date, order_no, order_type, channel,
                                table_session_id, table_id, table_name, guest_count, status, original_amount,
                                payable_amount, paid_amount, cost_amount, gross_profit, cashier_id, shift_id, created_at)
                            VALUES (?, 1001, 101, CURRENT_DATE, ?, 1, 1, ?, ?, ?, ?, 2, ?, ?, 0, ?, ?, 112, 700001, CURRENT_TIMESTAMP)
                            """, orderId, "D101T" + orderId, sessionId, tableId,
                            jdbc.queryForObject("SELECT table_name FROM biz_table WHERE id = ?", String.class, tableId),
                            2 + i * 2, amount, amount, cost.multiply(BigDecimal.valueOf(2)),
                            amount.subtract(cost.multiply(BigDecimal.valueOf(2))));
                    jdbc.update("""
                            INSERT INTO trade_order_item (id, tenant_id, store_id, order_id, business_date, item_no,
                                dish_id, dish_name, category_id, qty, original_price, sale_price, original_amount,
                                net_amount, cost_price, cost_amount, status, kitchen_status, sort)
                            VALUES (?, 1001, 101, ?, CURRENT_DATE, 1, ?, ?, ?, 2, ?, ?, ?, ?, ?, ?, 0, 2, 1)
                            """, idSeq++, orderId, dish.get("id"), dish.get("dish_name"), dish.get("category_id"),
                            price, price, amount, amount, cost, cost.multiply(BigDecimal.valueOf(2)));
                    jdbc.update("UPDATE biz_table SET status = 2 WHERE id = ?", tableId);
                }
            }
        }
        // 昨日日结（已复核），用于报表展示
        jdbc.update("""
                INSERT INTO fin_day_close (id, tenant_id, store_id, business_date, close_no, status, order_count,
                    dine_in_count, takeout_count, groupon_count, retail_count, guest_count, original_amount,
                    discount_amount, service_charge, round_off, payable_amount, paid_amount, credit_amount,
                    refund_count, refund_amount, cost_amount, gross_profit, gross_rate, avg_price, generated_at, reviewed_at)
                SELECT 740001, 1001, 101, DATEADD('DAY', -1, CURRENT_DATE), 'C101-DEMO', 2, COUNT(*),
                       SUM(CASE WHEN order_type = 1 THEN 1 ELSE 0 END), SUM(CASE WHEN order_type = 2 THEN 1 ELSE 0 END),
                       SUM(CASE WHEN order_type = 4 THEN 1 ELSE 0 END), SUM(CASE WHEN order_type = 3 THEN 1 ELSE 0 END),
                       COALESCE(SUM(guest_count),0), COALESCE(SUM(original_amount),0), COALESCE(SUM(discount_amount),0),
                       0, 0, COALESCE(SUM(payable_amount),0), COALESCE(SUM(paid_amount),0), 0, 0,
                       COALESCE(SUM(refund_amount),0), COALESCE(SUM(cost_amount),0), COALESCE(SUM(gross_profit),0), 0, 0,
                       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                FROM trade_order WHERE store_id = 101 AND business_date = DATEADD('DAY', -1, CURRENT_DATE)
                """);
        System.out.println("[Init] 已生成演示订单数据");
    }
}

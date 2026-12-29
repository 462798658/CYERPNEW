package com.chainpos.config;

import com.chainpos.common.IdGen;
import com.chainpos.security.PermissionService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class DataInitializer implements CommandLineRunner {
    private final JdbcTemplate jdbc;
    private final IdGen idGen;
    private final PermissionService permissionService;
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    public DataInitializer(JdbcTemplate jdbc, IdGen idGen, PermissionService permissionService,
                           @org.springframework.beans.factory.annotation.Value("${app.upload-dir:./data/uploads}")
                           String uploadDir) {
        this.jdbc = jdbc;
        this.idGen = idGen;
        this.permissionService = permissionService;
        this.uploadDir = uploadDir;
    }

    private final String uploadDir;

    private record RoleDef(long id, long tenantId, String code, String name, int type, int scope) {}
    private record UserDef(long id, long tenantId, long storeId, String username, String name, String position,
                           String roleCode, boolean platform) {}

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        seedMenus();
        seedRolesAndUsers();
        seedDemoBusiness();
        seedBadgeSampleImage();
        permissionService.invalidateAll();
        System.out.println("[Init] 菜单 " + count("sys_menu") + " 条，角色 " + count("sys_role")
                + " 个，用户 " + count("sys_user") + " 个，订单 " + count("trade_order") + " 单");
    }

    private long count(String table) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
        return n == null ? 0 : n;
    }

    private void seedMenus() throws Exception {
        if (count("sys_menu") > 0) return;
        ObjectMapper om = new ObjectMapper();
        List<Map<String, Object>> menus;
        try (InputStream in = new ClassPathResource("seed/menus.json").getInputStream()) {
            menus = om.readValue(in, new TypeReference<>() {});
        }
        for (Map<String, Object> m : menus) {
            jdbc.update("""
                    INSERT INTO sys_menu (id,parent_id,menu_name,menu_type,permission_code,route_path,component,icon,sort,
                                          client_type,platform_only,visible,status)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,1)
                    """,
                    longOf(m.get("id")), longOf(m.get("parentId")), str(m.get("name")), intOf(m.get("type"), 1),
                    str(m.get("perm")), str(m.get("path")), str(m.get("component")), str(m.get("icon")),
                    intOf(m.get("sort"), 0), intOf(m.get("clientType"), 1), intOf(m.get("platformOnly"), 0),
                    intOf(m.get("visible"), 1));
        }
    }

    /** 图片风格角标演示素材：首次启动时写入上传目录，供种子数据引用 */
    private void seedBadgeSampleImage() {
        try {
            java.nio.file.Path dir = java.nio.file.Paths.get(uploadDir).toAbsolutePath().normalize().resolve("badge");
            java.nio.file.Path target = dir.resolve("badge-sample.png");
            if (java.nio.file.Files.isRegularFile(target)) return;
            java.nio.file.Files.createDirectories(dir);
            try (InputStream in = new ClassPathResource("demo/badge-sample.png").getInputStream()) {
                java.nio.file.Files.copy(in, target);
            }
        } catch (Exception e) {
            System.out.println("[Init] 角标示例图片写入失败：" + e.getMessage());
        }
    }

    private void seedRolesAndUsers() {
        if (count("sys_role") > 0) return;
        List<RoleDef> roles = List.of(
                new RoleDef(1, 0, "PLATFORM_ADMIN", "平台管理员", 1, 1),
                new RoleDef(1101, 1001, "HQ_ADMIN", "总部管理员", 2, 2),
                new RoleDef(1102, 1001, "HQ_OPERATOR", "总部操作员", 2, 2),
                new RoleDef(1103, 1001, "FINANCE", "财务", 2, 2),
                new RoleDef(1104, 1001, "STORE_MANAGER", "门店店长", 3, 5),
                new RoleDef(1105, 1001, "CASHIER", "门店收银员", 3, 5),
                new RoleDef(1106, 1001, "WAREHOUSE", "库管", 3, 5),
                new RoleDef(1201, 1002, "HQ_ADMIN", "总部管理员", 2, 2),
                new RoleDef(1202, 1002, "STORE_MANAGER", "门店店长", 3, 5),
                new RoleDef(1203, 1002, "CASHIER", "门店收银员", 3, 5)
        );
        for (RoleDef r : roles) {
            jdbc.update("""
                    INSERT INTO sys_role (id,tenant_id,role_code,role_name,role_type,data_scope,is_system,status,deleted_flag)
                    VALUES (?,?,?,?,?,?,1,1,0)
                    """, r.id(), r.tenantId(), r.code(), r.name(), r.type(), r.scope());
        }

        List<Map<String, Object>> menus = jdbc.queryForList(
                "SELECT id, client_type, platform_only, permission_code FROM sys_menu ORDER BY id");
        Set<String> areaWritePerms = Set.of("basic:area:create", "basic:area:update",
                "basic:area:delete", "basic:area:status");
        Set<String> tableWritePerms = Set.of("basic:table:create", "basic:table:update",
                "basic:table:delete", "basic:table:status", "basic:table:batch", "basic:table:qrcode");
        Set<String> categoryWritePerms = Set.of("basic:category:create", "basic:category:update",
                "basic:category:delete", "basic:category:status", "basic:category:sort", "basic:category:import");
        Set<String> dishWritePerms = Set.of("basic:dish:create", "basic:dish:update", "basic:dish:delete",
                "basic:dish:status", "basic:dish:batch", "basic:dish:import", "basic:dish:image",
                "basic:dish:sort", "basic:dish:price");
        Set<String> comboWritePerms = Set.of("basic:combo:create", "basic:combo:update",
                "basic:combo:delete", "basic:combo:status", "basic:combo:image");
        Set<String> practiceWritePerms = Set.of("basic:practice:create", "basic:practice:update",
                "basic:practice:delete", "basic:practice:status", "basic:practice:sort", "basic:practice:import");
        Set<String> unitWritePerms = Set.of("basic:unit:create", "basic:unit:update",
                "basic:unit:delete", "basic:unit:status");
        Set<String> specWritePerms = Set.of("basic:spec:create", "basic:spec:update",
                "basic:spec:delete", "basic:spec:status");
        Set<String> badgeWritePerms = Set.of("basic:badge:create", "basic:badge:update",
                "basic:badge:delete", "basic:badge:status", "basic:badge:relate");
        Set<String> eatwayWritePerms = Set.of("basic:eatway:create", "basic:eatway:update",
                "basic:eatway:delete", "basic:eatway:status", "basic:eatway:sort");
        Set<String> mustorderWritePerms = Set.of("basic:mustorder:create", "basic:mustorder:update",
                "basic:mustorder:delete", "basic:mustorder:status");
        for (RoleDef r : roles) {
            boolean basicWritable = "HQ_ADMIN".equals(r.code()) || "HQ_OPERATOR".equals(r.code())
                    || "STORE_MANAGER".equals(r.code());
            boolean categoryWritable = "HQ_ADMIN".equals(r.code()) || "HQ_OPERATOR".equals(r.code());
            for (Map<String, Object> m : menus) {
                int client = intOf(m.get("client_type"), 1);
                int platformOnly = intOf(m.get("platform_only"), 0);
                String perm = str(m.get("permission_code"));
                boolean grant;
                if (r.id() == 1) {
                    grant = client == 1;
                } else if (r.type() == 2) {
                    grant = client == 1 && platformOnly == 0;
                } else {
                    grant = client == 2;
                }
                if (!basicWritable && areaWritePerms.contains(perm)) grant = false;
                if (!basicWritable && tableWritePerms.contains(perm)) grant = false;
                if (!categoryWritable && categoryWritePerms.contains(perm)) grant = false;
                if (!basicWritable && dishWritePerms.contains(perm)) grant = false;
                if (!basicWritable && comboWritePerms.contains(perm)) grant = false;
                if (!basicWritable && practiceWritePerms.contains(perm)) grant = false;
                if (!basicWritable && unitWritePerms.contains(perm)) grant = false;
                if (!basicWritable && specWritePerms.contains(perm)) grant = false;
                if (!basicWritable && badgeWritePerms.contains(perm)) grant = false;
                if (!basicWritable && eatwayWritePerms.contains(perm)) grant = false;
                if (!basicWritable && mustorderWritePerms.contains(perm)) grant = false;
                if (grant) {
                    jdbc.update("INSERT INTO sys_role_menu (id,tenant_id,role_id,menu_id,created_at) VALUES (?,?,?,?,CURRENT_TIMESTAMP)",
                            idGen.next(), r.tenantId(), r.id(), longOf(m.get("id")));
                }
            }
        }

        List<UserDef> users = List.of(
                new UserDef(101, 0, 0, "admin", "平台管理员", "平台运营", "PLATFORM_ADMIN", true),
                new UserDef(102, 1001, 0, "hqadmin", "周总部", "总部管理员", "HQ_ADMIN", false),
                new UserDef(103, 1001, 0, "hqoper", "吴运营", "总部运营", "HQ_OPERATOR", false),
                new UserDef(104, 1001, 0, "finance", "钱财务", "财务", "FINANCE", false),
                new UserDef(105, 1001, 101, "sm01", "赵店长", "店长", "STORE_MANAGER", false),
                new UserDef(106, 1001, 101, "cashier01", "李收银", "收银员", "CASHIER", false),
                new UserDef(107, 1001, 102, "cashier02", "王收银", "收银员", "CASHIER", false),
                new UserDef(108, 1001, 101, "wh01", "陈库管", "库管", "WAREHOUSE", false),
                new UserDef(109, 1001, 102, "sm02", "孙店长", "店长", "STORE_MANAGER", false),
                new UserDef(110, 1002, 0, "cdadmin", "李总部", "总部管理员", "HQ_ADMIN", false),
                new UserDef(111, 1002, 201, "cdsm", "周店长", "店长", "STORE_MANAGER", false),
                new UserDef(112, 1002, 201, "cdcashier", "何收银", "收银员", "CASHIER", false)
        );
        Map<String, Long> roleIds = new HashMap<>();
        for (RoleDef r : roles) {
            roleIds.put(r.tenantId() + ":" + r.code(), r.id());
        }
        Map<Long, List<Long>> tenantStores = new HashMap<>();
        tenantStores.put(1001L, List.of(101L, 102L, 103L));
        tenantStores.put(1002L, List.of(201L, 202L));
        for (UserDef u : users) {
            jdbc.update("""
                    INSERT INTO sys_user (id,tenant_id,store_id,employee_no,username,password_hash,real_name,phone,position,
                                          is_platform_admin,status,deleted_flag,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,1,0,CURRENT_TIMESTAMP)
                    """, u.id(), u.tenantId(), u.storeId(), "E" + u.id(), u.username(),
                    "{plain}123456", u.name(), "138" + String.format("%08d", u.id()), u.position(),
                    u.platform() ? 1 : 0);
            Long roleId = roleIds.get(u.tenantId() + ":" + u.roleCode());
            if (roleId != null) {
                jdbc.update("INSERT INTO sys_user_role (id,tenant_id,user_id,role_id,scope_type,scope_id,created_at) VALUES (?,?,?,?,1,0,CURRENT_TIMESTAMP)",
                        idGen.next(), u.tenantId(), u.id(), roleId);
            }
            List<Long> stores = u.storeId() > 0 ? List.of(u.storeId()) : tenantStores.getOrDefault(u.tenantId(), List.of());
            for (Long sid : stores) {
                jdbc.update("INSERT INTO sys_user_store (id,tenant_id,user_id,store_id,is_default,created_at) VALUES (?,?,?,?,?,CURRENT_TIMESTAMP)",
                        idGen.next(), u.tenantId(), u.id(), sid, Objects.equals(sid, u.storeId()) ? 1 : 0);
            }
        }
    }

    private void seedDemoBusiness() {
        if (count("trade_order") > 0) return;
        Random rnd = new Random(20261213L);
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> stores = jdbc.queryForList("SELECT id, tenant_id, store_code FROM sys_store WHERE deleted_flag = 0 ORDER BY id");
        Map<Long, Long> cashierByStore = Map.of(101L, 106L, 102L, 107L, 201L, 112L);
        Map<Long, Long> shiftByStore = Map.of(101L, 700001L, 102L, 700002L, 201L, 700003L);

        // 当前班次
        for (Map<String, Object> s : stores) {
            long sid = longOf(s.get("id"));
            if (sid != 101 && sid != 102 && sid != 201) continue;
            long cashier = cashierByStore.getOrDefault(sid, 106L);
            jdbc.update("""
                    INSERT INTO trade_shift (id,tenant_id,store_id,shift_no,shift_name,business_date,cashier_id,start_at,status,cash_should)
                    VALUES (?,?,?,?,?,?,?,?,0,500)
                    """, shiftByStore.get(sid), longOf(s.get("tenant_id")), sid, "S" + sid + "-" + today,
                    "早班", today, cashier, LocalDateTime.now().withHour(10).withMinute(0).withSecond(0).withNano(0));
        }

        // 历史订单
        for (Map<String, Object> s : stores) {
            long sid = longOf(s.get("id"));
            long tenant = longOf(s.get("tenant_id"));
            List<Map<String, Object>> dishes = jdbc.queryForList("""
                    SELECT d.id,d.category_id,d.dish_name,d.sale_price,d.cost_price
                    FROM prod_store_dish sd JOIN prod_dish d ON d.id = sd.dish_id
                    WHERE sd.store_id = ? AND sd.sale_status = 1
                    """, sid);
            if (dishes.isEmpty()) continue;
            List<Map<String, Object>> tables = jdbc.queryForList("SELECT id, table_name FROM biz_table WHERE store_id = ? ORDER BY id", sid);
            for (int day = 6; day >= 0; day--) {
                LocalDate bd = today.minusDays(day);
                int orderCount = 8 + rnd.nextInt(8);
                for (int i = 0; i < orderCount; i++) {
                    long oid = idGen.next();
                    int orderType = rnd.nextInt(10) == 0 ? 2 : 1;
                    Map<String, Object> table = tables.isEmpty() ? null : tables.get(rnd.nextInt(tables.size()));
                    String tableName = table == null || orderType == 2 ? "" : str(table.get("table_name"));
                    BigDecimal payable = BigDecimal.ZERO;
                    BigDecimal cost = BigDecimal.ZERO;
                    int itemCount = 1 + rnd.nextInt(3);
                    List<long[]> itemRows = new ArrayList<>();
                    for (int k = 0; k < itemCount; k++) {
                        itemRows.add(new long[]{longOf(dishes.get(rnd.nextInt(dishes.size())).get("id")), 1 + rnd.nextInt(3)});
                    }
                    for (long[] row : itemRows) {
                        Map<String, Object> d = dishes.stream().filter(x -> longOf(x.get("id")) == row[0]).findFirst().orElse(dishes.get(0));
                        BigDecimal qty = BigDecimal.valueOf(row[1]);
                        payable = payable.add(dec(d.get("sale_price")).multiply(qty));
                        cost = cost.add(dec(d.get("cost_price")).multiply(qty));
                    }
                    int roll = rnd.nextInt(100);
                    int status = roll < 82 ? 4 : roll < 90 ? 5 : roll < 95 ? 6 : 7;
                    BigDecimal paid = status == 4 ? payable : BigDecimal.ZERO;
                    BigDecimal credit = status == 5 && tenant == 1001 ? payable : BigDecimal.ZERO;
                    LocalDateTime createdAt = bd.atTime(11 + rnd.nextInt(11), rnd.nextInt(60));
                    jdbc.update("""
                            INSERT INTO trade_order (id,tenant_id,store_id,business_date,order_no,order_type,channel,table_id,table_name,
                                guest_count,status,original_amount,payable_amount,paid_amount,credit_amount,cost_amount,gross_profit,
                                cashier_id,shift_id,checkout_at,created_by,created_at,updated_at)
                            VALUES (?,?,?,?,?,?,1,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                            """, oid, tenant, sid, bd, "D" + sid + bd.toString().replace("-", "") + String.format("%03d", i + 1),
                            orderType, table == null ? 0L : longOf(table.get("id")), tableName,
                            1 + rnd.nextInt(4), status, payable, payable, paid, credit, cost, paid.subtract(cost),
                            cashierByStore.getOrDefault(sid, 106L), shiftByStore.getOrDefault(sid, 700001L),
                            status >= 4 && status <= 5 ? createdAt : null, cashierByStore.getOrDefault(sid, 106L), createdAt, createdAt);
                    for (long[] row : itemRows) {
                        Map<String, Object> d = dishes.stream().filter(x -> longOf(x.get("id")) == row[0]).findFirst().orElse(dishes.get(0));
                        BigDecimal qty = BigDecimal.valueOf(row[1]);
                        BigDecimal amount = dec(d.get("sale_price")).multiply(qty);
                        BigDecimal itemCost = dec(d.get("cost_price")).multiply(qty);
                        jdbc.update("""
                                INSERT INTO trade_order_item (id,tenant_id,store_id,order_id,dish_id,dish_name,category_id,
                                    unit_price,qty,amount,discount_amount,net_amount,cost_price,cost_amount,status,created_at)
                                VALUES (?,?,?,?,?,?,?,?,?,?,0,?,?,?,1,?)
                                """, idGen.next(), tenant, sid, oid, longOf(d.get("id")), str(d.get("dish_name")),
                                longOf(d.get("category_id")), dec(d.get("sale_price")), qty, amount, amount,
                                dec(d.get("cost_price")), itemCost, createdAt);
                    }
                    if (status == 4) {
                        int payType = 1 + rnd.nextInt(4);
                        String method = switch (payType) { case 1 -> "CASH"; case 2 -> "WECHAT"; case 3 -> "ALIPAY"; default -> "BANK"; };
                        jdbc.update("""
                                INSERT INTO trade_payment (id,tenant_id,store_id,business_date,order_id,pay_no,pay_type,method_code,amount,status,paid_at,created_at)
                                VALUES (?,?,?,?,?,?,?,?,?,1,?,?)
                                """, idGen.next(), tenant, sid, bd, oid, "P" + oid, payType, method, payable, createdAt, createdAt);
                    }
                    if (status == 7) {
                        jdbc.update("""
                                INSERT INTO trade_refund (id,tenant_id,store_id,business_date,order_id,refund_no,amount,reason,refund_type,status,created_by,created_at)
                                VALUES (?,?,?,?,?,?,?,?,1,1,?,?)
                                """, idGen.next(), tenant, sid, bd, oid, "R" + oid, payable, "顾客取消", cashierByStore.getOrDefault(sid, 106L), createdAt);
                    }
                    if (status == 5 && tenant == 1001) {
                        jdbc.update("""
                                INSERT INTO trade_credit_bill (id,tenant_id,store_id,business_date,bill_no,corp_id,order_id,amount,status,signer_name,bill_at,created_at)
                                VALUES (?,?,?,?,?,?,?,?,1,?,?,?)
                                """, idGen.next(), tenant, sid, bd, "C" + oid, 13001L, oid, payable, "签单人", createdAt, createdAt);
                    }
                }
            }
        }

        // 在开桌台（101 门店）
        openSession(10101L, 101L, 1001L, 2, today);
        openSession(10105L, 101L, 1001L, 8, today);

        // 昨日日结（待复核）
        for (Map<String, Object> s : stores) {
            long sid = longOf(s.get("id"));
            long tenant = longOf(s.get("tenant_id"));
            LocalDate bd = today.minusDays(1);
            Map<String, Object> agg = jdbc.queryForMap("""
                    SELECT COUNT(*) AS cnt, COALESCE(SUM(paid_amount),0) AS paid, COALESCE(SUM(credit_amount),0) AS credit,
                           COALESCE(SUM(refund_amount),0) AS refund, COALESCE(SUM(cost_amount),0) AS cost
                    FROM trade_order WHERE store_id = ? AND business_date = ?
                    """, sid, bd);
            jdbc.update("""
                    INSERT INTO fin_day_close (id,tenant_id,store_id,business_date,close_no,order_count,paid_amount,credit_amount,
                        refund_amount,cash_amount,online_amount,cost_amount,gross_profit,status,generate_by,generate_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,1,?,CURRENT_TIMESTAMP)
                    """, idGen.next(), tenant, sid, bd, "C" + sid + bd.toString().replace("-", ""),
                    longOf(agg.get("cnt")), dec(agg.get("paid")), dec(agg.get("credit")), dec(agg.get("refund")),
                    dec(agg.get("paid")).multiply(new BigDecimal("0.3")), dec(agg.get("paid")).multiply(new BigDecimal("0.7")),
                    dec(agg.get("cost")), dec(agg.get("paid")).subtract(dec(agg.get("cost"))), 102L);
        }
    }

    private void openSession(long tableId, long storeId, long tenantId, int guests, LocalDate today) {
        long sid = idGen.next();
        jdbc.update("""
                INSERT INTO biz_table_session (id,tenant_id,store_id,table_id,session_no,business_date,guest_count,
                    order_count,total_amount,paid_amount,deposit_amount,status,open_at,open_by,created_at)
                VALUES (?,?,?,?,?,?,?,0,0,0,0,2,CURRENT_TIMESTAMP,106,CURRENT_TIMESTAMP)
                """, sid, tenantId, storeId, tableId, "T" + tableId + today, today, guests);
        jdbc.update("UPDATE biz_table SET status = 2 WHERE id = ?", tableId);
    }

    private long longOf(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number n) return n.longValue();
        return Long.parseLong(String.valueOf(v));
    }

    private int intOf(Object v, int def) {
        if (v == null) return def;
        if (v instanceof Number n) return n.intValue();
        return Integer.parseInt(String.valueOf(v));
    }

    private String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private BigDecimal dec(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal b) return b;
        return new BigDecimal(String.valueOf(v));
    }
}

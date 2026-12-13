package com.chainpos.crud;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 元数据驱动 CRUD 注册表：从设计文档生成的 tables.json 读取字段定义，
 * 仅开放白名单资源，并按资源绑定权限码。
 */
@Component
public class CrudRegistry {
    public static final Map<String, String> PERMS = Map.ofEntries(
            Map.entry("sys_tenant", "platform:tenant:list"),
            Map.entry("sys_store", "system:store:list"),
            Map.entry("sys_region", "system:region:list"),
            Map.entry("sys_config", "system:param:update"),
            Map.entry("sys_merchant_profile", "system:merchant:view"),
            Map.entry("sys_oper_log", "system:log:list"),
            Map.entry("sys_login_log", "system:login-log:list"),
            Map.entry("sys_common_remark", "basic:business:remark:list"),
            Map.entry("sys_sms_config", "system:sms:update"),
            Map.entry("sys_miniapp_auth", "system:miniapp:update"),
            Map.entry("sys_mp_config", "system:mp:update"),
            Map.entry("sys_dict_type", "system:param:update"),
            Map.entry("sys_dict_item", "system:param:update"),
            Map.entry("sys_notify_msg", "dashboard:alert:view"),
            Map.entry("biz_area", "basic:table:area:list"),
            Map.entry("biz_table", "basic:table:list"),
            Map.entry("biz_surcharge", "basic:table:surcharge:list"),
            Map.entry("biz_pay_method", "basic:business:paymethod:list"),
            Map.entry("biz_reservation", "trade:reservation:list"),
            Map.entry("biz_queue_ticket", "trade:queue:list"),
            Map.entry("biz_buffet_rule", "basic:business:buffet:list"),
            Map.entry("biz_queue_config", "basic:business:queue:update"),
            Map.entry("dev_kds_config", "basic:business:kds:list"),
            Map.entry("prod_category", "basic:dish:category:list"),
            Map.entry("prod_dish", "basic:dish:list"),
            Map.entry("prod_store_dish", "system:store-dish:list"),
            Map.entry("prod_unit", "basic:dish:unit:list"),
            Map.entry("prod_flavor_group", "basic:dish:flavor:list"),
            Map.entry("prod_flavor_item", "basic:dish:flavor:list"),
            Map.entry("prod_spec_group", "basic:dish:spec:list"),
            Map.entry("prod_spec_item", "basic:dish:spec:list"),
            Map.entry("prod_dish_sku", "basic:dish:spec:list"),
            Map.entry("prod_combo", "basic:dish:combo:list"),
            Map.entry("prod_combo_item", "basic:dish:combo:list"),
            Map.entry("prod_tag", "basic:dish:tag:list"),
            Map.entry("prod_dish_tag", "basic:dish:tag:list"),
            Map.entry("prod_multi_eat", "basic:dish:multieat:list"),
            Map.entry("prod_finance_category", "basic:dish:finance:list"),
            Map.entry("prod_required_dish", "basic:business:required:list"),
            Map.entry("prod_commission_rule", "basic:business:commission:list"),
            Map.entry("mem_type", "member:type:list"),
            Map.entry("mem_level", "member:type:list"),
            Map.entry("mem_member", "member:member:list"),
            Map.entry("mem_card_issue", "member:card:list"),
            Map.entry("mem_setting", "member:setting:update"),
            Map.entry("mem_group", "member:group:list"),
            Map.entry("mem_coupon_template", "member:coupon:list"),
            Map.entry("mem_coupon", "member:coupon:list"),
            Map.entry("mem_recharge_rule", "member:recharge-rule:list"),
            Map.entry("mem_point_rule", "member:point-rule:list"),
            Map.entry("mem_wallet_txn", "member:report:txn-detail"),
            Map.entry("mem_point_txn", "member:report:point"),
            Map.entry("mem_mall_goods", "marketing:mall:list"),
            Map.entry("mkt_promotion", "marketing:promotion:list"),
            Map.entry("mkt_member_activity", "marketing:member:list"),
            Map.entry("inv_material_type", "inventory:material-type:list"),
            Map.entry("inv_material", "inventory:material:list"),
            Map.entry("inv_dish_recipe", "inventory:recipe:list"),
            Map.entry("inv_supplier", "inventory:supplier:list"),
            Map.entry("inv_warehouse", "inventory:warehouse:list"),
            Map.entry("inv_setting", "inventory:setting:update"),
            Map.entry("inv_stock", "inventory:report:stock"),
            Map.entry("inv_bill", "inventory:bill:purchase"),
            Map.entry("inv_bill_item", "inventory:bill:purchase"),
            Map.entry("dev_printer", "system:printer:list"),
            Map.entry("dev_device", "system:device:list"),
            Map.entry("pay_channel", "system:pay-channel:list"),
            Map.entry("corp_account", "credit:account:list"),
            Map.entry("corp_signer", "credit:account:list"),
            Map.entry("trade_credit_bill", "credit:bill:list"),
            Map.entry("trade_o2o_order", "o2o:order:list"),
            Map.entry("trade_o2o_dish_map", "o2o:dish-map:list"),
            Map.entry("trade_groupon_voucher", "trade:groupon:verify")
    );

    private static final Set<String> READ_ONLY = Set.of(
            "sys_oper_log", "sys_login_log", "inv_stock", "mem_wallet_txn", "mem_point_txn",
            "trade_o2o_order", "trade_credit_bill", "sys_notify_msg");

    /** 外键字段 -> 引用资源 */
    public static final Map<String, String> REFS = Map.ofEntries(
            Map.entry("storeId", "sys_store"),
            Map.entry("areaId", "biz_area"),
            Map.entry("tableId", "biz_table"),
            Map.entry("tableSessionId", "biz_table_session"),
            Map.entry("categoryId", "prod_category"),
            Map.entry("unitId", "prod_unit"),
            Map.entry("dishId", "prod_dish"),
            Map.entry("sourceDishId", "prod_dish"),
            Map.entry("memberId", "mem_member"),
            Map.entry("memberTypeId", "mem_type"),
            Map.entry("levelId", "mem_level"),
            Map.entry("templateId", "mem_coupon_template"),
            Map.entry("warehouseId", "inv_warehouse"),
            Map.entry("materialId", "inv_material"),
            Map.entry("supplierId", "inv_supplier"),
            Map.entry("corpId", "corp_account"),
            Map.entry("signerId", "corp_signer"),
            Map.entry("orderId", "trade_order")
    );

    public static final Map<String, String> LABEL_FIELDS = Map.ofEntries(
            Map.entry("sys_store", "storeName"),
            Map.entry("biz_area", "areaName"),
            Map.entry("biz_table", "tableName"),
            Map.entry("biz_table_session", "sessionNo"),
            Map.entry("prod_category", "categoryName"),
            Map.entry("prod_unit", "unitName"),
            Map.entry("prod_dish", "dishName"),
            Map.entry("mem_member", "memberName"),
            Map.entry("mem_type", "typeName"),
            Map.entry("mem_level", "levelName"),
            Map.entry("mem_coupon_template", "couponName"),
            Map.entry("inv_warehouse", "warehouseName"),
            Map.entry("inv_material", "materialName"),
            Map.entry("inv_supplier", "supplierName"),
            Map.entry("corp_account", "corpName"),
            Map.entry("corp_signer", "signerName"),
            Map.entry("trade_order", "orderNo")
    );

    @Data
    public static class ColumnMeta {
        public String field;
        public String column;
        public String label;
        public String type;
        public boolean nullable;
        public List<Map<String, Object>> options = new ArrayList<>();
    }

    @Data
    public static class ResourceMeta {
        public String resource;
        public String table;
        public String label;
        public String perm;
        public boolean readOnly;
        public boolean storeScoped;
        public boolean softDelete;
        public Class<?> entityClass;
        @SuppressWarnings("rawtypes")
        public BaseMapper mapper;
        public List<ColumnMeta> columns = new ArrayList<>();
        public Map<String, String> refs = new LinkedHashMap<>();
    }

    private final ApplicationContext context;
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, ResourceMeta> registry = new LinkedHashMap<>();

    public CrudRegistry(ApplicationContext context) {
        this.context = context;
    }

    @PostConstruct
    @SuppressWarnings("unchecked")
    public void load() throws Exception {
        Map<String, Object> tables = json.readValue(
                new ClassPathResource("meta/tables.json").getInputStream(), Map.class);
        for (String table : PERMS.keySet()) {
            Object raw = tables.get(table);
            if (!(raw instanceof Map<?, ?> def)) {
                continue;
            }
            ResourceMeta m = new ResourceMeta();
            m.resource = table;
            m.table = table;
            m.label = String.valueOf(def.get("label"));
            m.perm = PERMS.get(table);
            m.readOnly = READ_ONLY.contains(table);
            m.storeScoped = Boolean.TRUE.equals(def.get("store"));
            m.softDelete = Boolean.TRUE.equals(def.get("softDelete"));
            m.entityClass = Class.forName("com.chainpos.entity." + def.get("class"));
            Class<?> mapperClass = Class.forName("com.chainpos.mapper." + def.get("class") + "Mapper");
            m.mapper = (BaseMapper<Object>) context.getBean(mapperClass);
            List<Map<String, Object>> cols = (List<Map<String, Object>>) def.get("columns");
            for (Map<String, Object> c : cols) {
                String field = String.valueOf(c.get("field"));
                if (field.equals("tenantId") || field.equals("createdBy") || field.equals("updatedBy")
                        || field.equals("deletedFlag") || field.equals("version")
                        || field.equals("passwordHash")) {
                    continue;
                }
                ColumnMeta cm = new ColumnMeta();
                cm.field = field;
                cm.column = String.valueOf(c.get("column"));
                cm.label = String.valueOf(c.get("label"));
                cm.type = String.valueOf(c.get("type"));
                cm.nullable = Boolean.TRUE.equals(c.get("nullable"));
                Object enums = c.get("enum");
                if (enums instanceof List<?> list) {
                    cm.options = (List<Map<String, Object>>) list;
                }
                m.columns.add(cm);
                if (REFS.containsKey(field)) {
                    m.refs.put(field, REFS.get(field));
                }
            }
            registry.put(table, m);
        }
        System.out.println("[CrudRegistry] 已开放资源 " + registry.size() + " 个");
    }

    public ResourceMeta get(String resource) {
        return registry.get(resource);
    }

    public Collection<ResourceMeta> all() {
        return registry.values();
    }

    public ResourceMeta require(String resource) {
        ResourceMeta m = registry.get(resource);
        if (m == null) {
            throw new com.chainpos.common.BizException(404, "资源不存在：" + resource);
        }
        return m;
    }
}

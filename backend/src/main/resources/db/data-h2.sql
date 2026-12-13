-- 演示租户与主数据（H2 开发库）。生产环境请使用 sql/schema-mysql.sql + 正式初始化脚本。
-- 账号密码均为 123456，启动时由 DataInitializer 统一 BCrypt 加密。

-- 租户
INSERT INTO sys_tenant (id, tenant_code, tenant_name, short_name, industry_type, contact_name, contact_phone, status, isolation_mode, db_key, plan_id, max_store, max_user, remark)
VALUES (1001, 'XWF', '鲜味坊餐饮集团', '鲜味坊', 1, '张经理', '13800000001', 1, 1, 'default', 0, 20, 200, '演示租户：正餐+快餐'),
       (1002, 'SXHG', '蜀香火锅有限公司', '蜀香火锅', 3, '李经理', '13800000002', 1, 1, 'default', 0, 10, 100, '演示租户：火锅');

-- 区域
INSERT INTO sys_region (id, tenant_id, parent_id, region_code, region_name, level, path, manager_user_id, sort, status)
VALUES (11, 1001, 0, 'SH', '上海大区', 1, '/11/', 101, 1, 1),
       (12, 1002, 0, 'CD', '成都大区', 1, '/12/', 201, 1, 1);

-- 门店
INSERT INTO sys_store (id, tenant_id, region_id, store_code, store_name, store_type, business_mode, service_mode, status, province, city, district, address, phone, manager_user_id, price_mode, dish_scope)
VALUES (101, 1001, 11, 'SH001', '人民广场店', 1, 3, 2, 1, '上海市', '上海市', '黄浦区', '南京东路 100 号', '021-60000001', 111, 1, 3),
       (102, 1001, 11, 'SH002', '滨江店', 2, 3, 1, 1, '上海市', '上海市', '浦东新区', '滨江大道 88 号', '021-60000002', 114, 2, 3),
       (103, 1001, 11, 'SH003', '高新店', 1, 1, 2, 1, '上海市', '上海市', '徐汇区', '漕河泾 66 号', '021-60000003', 0, 1, 1),
       (201, 1002, 12, 'CD001', '春熙路店', 3, 3, 2, 1, '四川省', '成都市', '锦江区', '春熙路 1 号', '028-80000001', 211, 1, 3);

-- 角色
INSERT INTO sys_role (id, tenant_id, role_code, role_name, role_type, data_scope, is_system, status, remark)
VALUES (1, 0, 'PLATFORM_ADMIN', '平台管理员', 1, 1, 1, 1, '平台运营'),
       (1101, 1001, 'HQ_ADMIN', '总部管理员', 2, 2, 1, 1, '租户全量权限'),
       (1102, 1001, 'HQ_OPERATOR', '总部操作员', 2, 2, 0, 1, '菜品/营销/会员运营'),
       (1103, 1001, 'FINANCE', '财务', 2, 2, 0, 1, '对账/日结/报表'),
       (1104, 1001, 'STORE_MANAGER', '门店店长', 3, 5, 0, 1, '本店经营与审批'),
       (1105, 1001, 'CASHIER', '门店收银员', 3, 5, 0, 1, '开台点餐结账'),
       (1106, 1001, 'WAREHOUSE', '库管', 3, 5, 0, 1, '库存单据'),
       (1201, 1002, 'HQ_ADMIN', '总部管理员', 2, 2, 1, 1, '租户全量权限'),
       (1202, 1002, 'STORE_MANAGER', '门店店长', 3, 5, 0, 1, '本店经营'),
       (1203, 1002, 'CASHIER', '门店收银员', 3, 5, 0, 1, '开台点餐结账');

-- 用户
INSERT INTO sys_user (id, tenant_id, store_id, employee_no, username, password_hash, real_name, position, is_platform_admin, status)
VALUES (1, 0, 0, 'P0001', 'admin', '{plain}123456', '平台管理员', '平台运营', 1, 1),
       (101, 1001, 0, 'E1001', 'hqadmin', '{plain}123456', '周总部', '总部管理员', 0, 1),
       (102, 1001, 0, 'E1002', 'hqoper', '{plain}123456', '吴运营', '总部操作员', 0, 1),
       (103, 1001, 0, 'E1003', 'finance', '{plain}123456', '钱财务', '财务', 0, 1),
       (111, 1001, 101, 'E1101', 'sm01', '{plain}123456', '孙店长', '店长', 0, 1),
       (112, 1001, 101, 'E1102', 'cashier01', '{plain}123456', '李收银', '收银员', 0, 1),
       (113, 1001, 101, 'E1103', 'cashier02', '{plain}123456', '王收银', '收银员', 0, 1),
       (114, 1001, 102, 'E1104', 'sm02', '{plain}123456', '赵店长', '店长', 0, 1),
       (115, 1001, 101, 'E1105', 'wh01', '{plain}123456', '陈库管', '库管', 0, 1),
       (201, 1002, 0, 'E2001', 'cdadmin', '{plain}123456', '何总部', '总部管理员', 0, 1),
       (211, 1002, 201, 'E2101', 'cdsm', '{plain}123456', '杨店长', '店长', 0, 1),
       (212, 1002, 201, 'E2102', 'cdcashier', '{plain}123456', '刘收银', '收银员', 0, 1);

INSERT INTO sys_user_role (id, tenant_id, user_id, role_id, scope_type, scope_id)
VALUES (5001, 0, 1, 1, 1, 0),
       (5011, 1001, 101, 1101, 1, 0),
       (5012, 1001, 102, 1102, 1, 0),
       (5013, 1001, 103, 1103, 1, 0),
       (5014, 1001, 111, 1104, 3, 101),
       (5015, 1001, 112, 1105, 3, 101),
       (5016, 1001, 113, 1105, 3, 101),
       (5017, 1001, 114, 1104, 3, 102),
       (5018, 1001, 115, 1106, 3, 101),
       (5021, 1002, 201, 1201, 1, 0),
       (5022, 1002, 211, 1202, 3, 201),
       (5023, 1002, 212, 1203, 3, 201);

INSERT INTO sys_user_store (id, tenant_id, user_id, store_id, is_default)
VALUES (5101, 1001, 111, 101, 1),
       (5102, 1001, 112, 101, 1),
       (5103, 1001, 113, 101, 1),
       (5104, 1001, 114, 102, 1),
       (5105, 1001, 115, 101, 1),
       (5106, 1001, 101, 101, 0),
       (5107, 1001, 101, 102, 0),
       (5108, 1001, 101, 103, 0),
       (5111, 1002, 211, 201, 1),
       (5112, 1002, 212, 201, 1),
       (5113, 1002, 201, 201, 0);

-- 付款方式
INSERT INTO biz_pay_method (id, tenant_id, store_id, method_code, method_name, pay_type, is_cash, is_online, is_real_income, need_change, sort, status)
VALUES (101001, 1001, 101, 'CASH', '现金', 1, 1, 0, 1, 1, 1, 1),
       (101002, 1001, 101, 'WECHAT', '微信支付', 2, 0, 1, 1, 0, 2, 1),
       (101003, 1001, 101, 'ALIPAY', '支付宝', 3, 0, 1, 1, 0, 3, 1),
       (101004, 1001, 101, 'BANK', '银行卡', 4, 0, 1, 1, 0, 4, 1),
       (101005, 1001, 101, 'MEMBER', '会员储值', 5, 0, 0, 1, 0, 5, 1),
       (101006, 1001, 101, 'CREDIT', '企业挂账', 6, 0, 0, 0, 0, 6, 1),
       (101007, 1001, 101, 'GROUPON', '团购券', 7, 0, 0, 1, 0, 7, 1),
       (102001, 1001, 102, 'CASH', '现金', 1, 1, 0, 1, 1, 1, 1),
       (102002, 1001, 102, 'WECHAT', '微信支付', 2, 0, 1, 1, 0, 2, 1),
       (102003, 1001, 102, 'ALIPAY', '支付宝', 3, 0, 1, 1, 0, 3, 1),
       (102004, 1001, 102, 'MEMBER', '会员储值', 5, 0, 0, 1, 0, 5, 1),
       (103001, 1001, 103, 'CASH', '现金', 1, 1, 0, 1, 1, 1, 1),
       (103002, 1001, 103, 'WECHAT', '微信支付', 2, 0, 1, 1, 0, 2, 1),
       (201001, 1002, 201, 'CASH', '现金', 1, 1, 0, 1, 1, 1, 1),
       (201002, 1002, 201, 'WECHAT', '微信支付', 2, 0, 1, 1, 0, 2, 1),
       (201003, 1002, 201, 'ALIPAY', '支付宝', 3, 0, 1, 1, 0, 3, 1);

-- 桌台区域
INSERT INTO biz_area (id, tenant_id, store_id, area_code, area_name, area_type, sort, status)
VALUES (1011, 1001, 101, 'HALL', '大厅', 1, 1, 1),
       (1012, 1001, 101, 'ROOM', '包间', 2, 2, 1),
       (1013, 1001, 101, 'OUT', '外摆', 3, 3, 1),
       (1021, 1001, 102, 'HALL', '大厅', 1, 1, 1),
       (1022, 1001, 102, 'ROOM', '包间', 2, 2, 1),
       (1031, 1001, 103, 'HALL', '大厅', 1, 1, 1),
       (2011, 1002, 201, 'HALL', '大厅', 1, 1, 1),
       (2012, 1002, 201, 'ROOM', '包间', 2, 2, 1);

-- 桌台
INSERT INTO biz_table (id, tenant_id, store_id, area_id, table_code, table_name, table_type, seat_count, status, sort)
VALUES (10101, 1001, 101, 1011, 'A01', 'A01 四人桌', 1, 4, 1, 1),
       (10102, 1001, 101, 1011, 'A02', 'A02 四人桌', 1, 4, 1, 2),
       (10103, 1001, 101, 1011, 'A03', 'A03 六人桌', 1, 6, 1, 3),
       (10104, 1001, 101, 1011, 'A04', 'A04 四人桌', 1, 4, 1, 4),
       (10105, 1001, 101, 1011, 'A05', 'A05 双人桌', 2, 2, 1, 5),
       (10106, 1001, 101, 1011, 'A06', 'A06 双人桌', 2, 2, 1, 6),
       (10107, 1001, 101, 1012, 'B01', 'B01 包间', 3, 10, 1, 7),
       (10108, 1001, 101, 1012, 'B02', 'B02 包间', 3, 8, 1, 8),
       (10109, 1001, 101, 1013, 'C01', 'C01 外摆', 5, 4, 1, 9),
       (10110, 1001, 101, 1013, 'C02', 'C02 外摆', 5, 4, 1, 10),
       (10111, 1001, 101, 1011, 'A07', 'A07 圆桌', 2, 8, 1, 11),
       (10112, 1001, 101, 1011, 'A08', 'A08 圆桌', 2, 8, 1, 12),
       (10201, 1001, 102, 1021, 'A01', 'A01 四人桌', 1, 4, 1, 1),
       (10202, 1001, 102, 1021, 'A02', 'A02 四人桌', 1, 4, 1, 2),
       (10203, 1001, 102, 1021, 'A03', 'A03 六人桌', 1, 6, 1, 3),
       (10204, 1001, 102, 1021, 'A04', 'A04 四人桌', 1, 4, 1, 4),
       (10205, 1001, 102, 1022, 'B01', 'B01 包间', 3, 12, 1, 5),
       (10206, 1001, 102, 1022, 'B02', 'B02 包间', 3, 10, 1, 6),
       (10207, 1001, 102, 1021, 'A05', 'A05 双人桌', 2, 2, 1, 7),
       (10208, 1001, 102, 1021, 'A06', 'A06 双人桌', 2, 2, 1, 8),
       (10301, 1001, 103, 1031, 'A01', 'A01 四人桌', 1, 4, 1, 1),
       (10302, 1001, 103, 1031, 'A02', 'A02 四人桌', 1, 4, 1, 2),
       (10303, 1001, 103, 1031, 'A03', 'A03 六人桌', 1, 6, 1, 3),
       (10304, 1001, 103, 1031, 'A04', 'A04 四人桌', 1, 4, 1, 4),
       (10305, 1001, 103, 1031, 'A05', 'A05 双人桌', 2, 2, 1, 5),
       (10306, 1001, 103, 1031, 'A06', 'A06 双人桌', 2, 2, 1, 6),
       (20101, 1002, 201, 2011, 'A01', 'A01 火锅桌', 2, 6, 1, 1),
       (20102, 1002, 201, 2011, 'A02', 'A02 火锅桌', 2, 6, 1, 2),
       (20103, 1002, 201, 2011, 'A03', 'A03 火锅桌', 2, 8, 1, 3),
       (20104, 1002, 201, 2012, 'B01', 'B01 包间', 3, 10, 1, 4),
       (20105, 1002, 201, 2012, 'B02', 'B02 包间', 3, 12, 1, 5),
       (20106, 1002, 201, 2011, 'A04', 'A04 火锅桌', 2, 4, 1, 6);

-- 菜品分类
INSERT INTO prod_category (id, tenant_id, store_id, parent_id, category_code, category_name, category_type, kitchen_dept, sort, status)
VALUES (2001, 1001, 0, 0, 'HOT', '热菜', 1, '热菜档', 1, 1),
       (2002, 1001, 0, 0, 'COLD', '凉菜', 1, '凉菜档', 2, 1),
       (2003, 1001, 0, 0, 'STAPLE', '主食', 1, '主食档', 3, 1),
       (2004, 1001, 0, 0, 'DRINK', '饮品', 1, '吧台', 4, 1),
       (2005, 1001, 0, 0, 'SOUP', '汤羹', 1, '热菜档', 5, 1),
       (2006, 1001, 0, 0, 'SNACK', '小吃', 1, '小吃档', 6, 1),
       (2101, 1002, 0, 0, 'POT', '锅底', 1, '锅底档', 1, 1),
       (2102, 1002, 0, 0, 'MEAT', '涮品', 1, '切配档', 2, 1),
       (2103, 1002, 0, 0, 'SNACK', '小吃', 1, '小吃档', 3, 1),
       (2104, 1002, 0, 0, 'DRINK', '饮品', 1, '吧台', 4, 1);

INSERT INTO prod_finance_category (id, tenant_id, fc_code, fc_name, revenue_type, cost_ratio, sort, status)
VALUES (3001, 1001, 'FOOD', '餐饮收入', 1, 0, 1, 1),
       (3002, 1001, 'DRINK', '酒水收入', 2, 0, 2, 1),
       (3101, 1002, 'FOOD', '火锅收入', 1, 0, 1, 1);

INSERT INTO prod_unit (id, tenant_id, unit_code, unit_name, unit_type, precision, sort, status)
VALUES (4001, 1001, 'FEN', '份', 1, 0, 1, 1),
       (4002, 1001, 'JIN', '斤', 2, 2, 2, 1),
       (4003, 1001, 'BEI', '杯', 3, 0, 3, 1),
       (4004, 1002, 'FEN', '份', 1, 0, 1, 1);

INSERT INTO prod_flavor_group (id, tenant_id, group_code, group_name, is_required, max_choose, sort, status)
VALUES (5001, 1001, 'SPICY', '辣度', 1, 1, 1, 1),
       (5002, 1001, 'TEMP', '温度', 0, 1, 2, 1);

INSERT INTO prod_flavor_item (id, tenant_id, group_id, item_name, add_price, is_default, sort, status)
VALUES (50011, 1001, 5001, '微辣', 0, 1, 1, 1),
       (50012, 1001, 5001, '中辣', 0, 0, 2, 1),
       (50013, 1001, 5001, '特辣', 0, 0, 3, 1),
       (50021, 1001, 5002, '常温', 0, 1, 1, 1),
       (50022, 1001, 5002, '加冰', 0, 0, 2, 1),
       (50023, 1001, 5002, '加热', 0, 0, 3, 1);

INSERT INTO prod_spec_group (id, tenant_id, group_code, group_name, is_multiple, sort, status)
VALUES (6001, 1001, 'SIZE', '份量', 0, 1, 1);

INSERT INTO prod_spec_item (id, tenant_id, group_id, item_name, add_price, is_default, sort, status)
VALUES (60011, 1001, 6001, '小份', -5, 0, 1, 1),
       (60012, 1001, 6001, '标准份', 0, 1, 2, 1),
       (60013, 1001, 6001, '大份', 8, 0, 3, 1);

INSERT INTO prod_tag (id, tenant_id, tag_code, tag_name, tag_type, color, sort, status)
VALUES (7001, 1001, 'SIGN', '招牌', 1, '#E6A23C', 1, 1),
       (7002, 1001, 'NEW', '新品', 1, '#67C23A', 2, 1),
       (7003, 1001, 'HOT', '热销', 1, '#F56C6C', 3, 1);

-- 菜品（总部统一）
INSERT INTO prod_dish (id, tenant_id, store_id, scope_type, dish_code, dish_name, pinyin, category_id, finance_category_id, unit_id, dish_type, flavor_group_id, sale_price, member_price, cost_price, kitchen_dept, stock_mode, status, sort)
VALUES (8001, 1001, 0, 1, 'D001', '宫保鸡丁', 'GBJD', 2001, 3001, 4001, 1, 5001, 38, 35, 12.5, '热菜档', 1, 1, 1),
       (8002, 1001, 0, 1, 'D002', '鱼香肉丝', 'YXRS', 2001, 3001, 4001, 1, 5001, 32, 30, 10.0, '热菜档', 1, 1, 2),
       (8003, 1001, 0, 1, 'D003', '麻婆豆腐', 'MPDF', 2001, 3001, 4001, 1, 5001, 26, 24, 6.0, '热菜档', 1, 1, 3),
       (8004, 1001, 0, 1, 'D004', '回锅肉', 'HGR', 2001, 3001, 4001, 1, 5001, 42, 38, 16.0, '热菜档', 1, 1, 4),
       (8005, 1001, 0, 1, 'D005', '凉拌黄瓜', 'LBHG', 2002, 3001, 4001, 1, 0, 16, 14, 3.5, '凉菜档', 1, 1, 5),
       (8006, 1001, 0, 1, 'D006', '口水鸡', 'KSJ', 2002, 3001, 4001, 1, 5001, 28, 26, 9.0, '凉菜档', 1, 1, 6),
       (8007, 1001, 0, 1, 'D007', '蛋炒饭', 'DCF', 2003, 3001, 4001, 1, 0, 18, 16, 4.5, '主食档', 1, 1, 7),
       (8008, 1001, 0, 1, 'D008', '米饭', 'MF', 2003, 3001, 4001, 1, 0, 3, 3, 0.8, '主食档', 1, 1, 8),
       (8009, 1001, 0, 1, 'D009', '酸梅汤', 'SMT', 2004, 3002, 4003, 1, 5002, 12, 10, 2.5, '吧台', 1, 1, 9),
       (8010, 1001, 0, 1, 'D010', '可乐', 'KL', 2004, 3002, 4003, 1, 5002, 6, 6, 2.5, '吧台', 1, 1, 10),
       (8011, 1001, 0, 1, 'D011', '番茄蛋汤', 'FQDT', 2005, 3001, 4001, 1, 0, 20, 18, 5.0, '热菜档', 1, 1, 11),
       (8012, 1001, 0, 1, 'D012', '小笼包', 'XLB', 2003, 3001, 4001, 1, 0, 22, 20, 7.0, '主食档', 1, 1, 12),
       (8013, 1001, 0, 1, 'D013', '红糖糍粑', 'HTCB', 2006, 3001, 4001, 1, 0, 18, 16, 5.0, '小吃档', 1, 1, 13),
       (8014, 1001, 0, 1, 'D014', '麻辣香锅', 'MLXG', 2001, 3001, 4001, 1, 5001, 58, 52, 22.0, '热菜档', 1, 1, 14),
       (8015, 1001, 0, 1, 'D015', '毛血旺', 'MXW', 2001, 3001, 4001, 1, 5001, 68, 62, 26.0, '热菜档', 1, 1, 15),
       (8016, 1001, 0, 1, 'D016', '水煮鱼', 'SZY', 2001, 3001, 4001, 1, 5001, 78, 72, 32.0, '热菜档', 1, 1, 16),
       (8017, 1001, 0, 1, 'D017', '干锅花菜', 'GGHC', 2001, 3001, 4001, 1, 5001, 36, 33, 11.0, '热菜档', 1, 1, 17),
       (8018, 1001, 0, 1, 'D018', '酸辣粉', 'SLF', 2003, 3001, 4001, 1, 5001, 16, 14, 4.0, '主食档', 1, 1, 18),
       (8019, 1001, 0, 1, 'D019', '柠檬茶', 'NMC', 2004, 3002, 4003, 1, 5002, 14, 12, 3.5, '吧台', 1, 1, 19),
       (8020, 1001, 0, 1, 'D020', '鲜榨橙汁', 'XZCZ', 2004, 3002, 4003, 1, 5002, 20, 18, 6.0, '吧台', 1, 1, 20),
       (8101, 1001, 101, 2, 'S101-01', '本店特色烤鱼', 'BDPKY', 2001, 3001, 4001, 1, 5001, 88, 82, 36.0, '热菜档', 1, 1, 21),
       (8201, 1002, 0, 1, 'H001', '牛油锅底', 'NYGD', 2101, 3101, 4004, 1, 0, 48, 45, 15.0, '锅底档', 1, 1, 1),
       (8202, 1002, 0, 1, 'H002', '番茄锅底', 'FQGD', 2101, 3101, 4004, 1, 0, 38, 35, 12.0, '锅底档', 1, 1, 2),
       (8203, 1002, 0, 1, 'H003', '鲜毛肚', 'XMD', 2102, 3101, 4004, 1, 0, 42, 40, 22.0, '切配档', 1, 1, 3),
       (8204, 1002, 0, 1, 'H004', '精品肥牛', 'JPFN', 2102, 3101, 4004, 1, 0, 48, 45, 26.0, '切配档', 1, 1, 4),
       (8205, 1002, 0, 1, 'H005', '手打虾滑', 'SDXH', 2102, 3101, 4004, 1, 0, 38, 35, 18.0, '切配档', 1, 1, 5),
       (8206, 1002, 0, 1, 'H006', '鸭血', 'YX', 2102, 3101, 4004, 1, 0, 18, 16, 5.0, '切配档', 1, 1, 6),
       (8207, 1002, 0, 1, 'H007', '冰粉', 'BF', 2103, 3101, 4004, 1, 0, 12, 10, 3.0, '小吃档', 1, 1, 7),
       (8208, 1002, 0, 1, 'H008', '酸梅汤', 'SMT', 2104, 3101, 4004, 1, 0, 15, 13, 4.0, '吧台', 1, 1, 8);

-- 门店菜品（上架关系）
INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_status, sale_price, member_price, sold_out, is_recommend, sort)
SELECT 900000 + ROW_NUMBER() OVER (ORDER BY d.id), 1001, 101, d.id, 1, 0, 0,
       CASE WHEN d.id = 8016 THEN 1 ELSE 0 END,
       CASE WHEN d.id IN (8001, 8014, 8015) THEN 1 ELSE 0 END, d.sort
FROM prod_dish d WHERE d.tenant_id = 1001 AND d.status = 1 AND d.store_id IN (0, 101);

INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_status, sale_price, sold_out, sort)
SELECT 910000 + ROW_NUMBER() OVER (ORDER BY d.id), 1001, 102, d.id, 1, 0, 0, d.sort
FROM prod_dish d WHERE d.tenant_id = 1001 AND d.store_id = 0 AND d.id BETWEEN 8001 AND 8010;

INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_status, sale_price, sold_out, sort)
SELECT 920000 + ROW_NUMBER() OVER (ORDER BY d.id), 1001, 103, d.id, 1, 0, 0, d.sort
FROM prod_dish d WHERE d.tenant_id = 1001 AND d.store_id = 0 AND d.id BETWEEN 8001 AND 8016;

INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_status, sale_price, sold_out, sort)
SELECT 930000 + ROW_NUMBER() OVER (ORDER BY d.id), 1002, 201, d.id, 1, 0, 0, d.sort
FROM prod_dish d WHERE d.tenant_id = 1002 AND d.status = 1;

-- 会员类型 / 等级 / 设置
INSERT INTO mem_type (id, tenant_id, type_code, type_name, card_prefix, card_scope, init_balance, card_price, valid_months, discount_rate, point_rate, is_stored, is_default, status)
VALUES (9101, 1001, 'STORED', '储值卡', 'XW', 2, 0, 0, 0, 0.9500, 1.0000, 1, 1, 1),
       (9102, 1001, 'NORMAL', '普通会员', 'XW', 2, 0, 0, 0, 1.0000, 1.0000, 0, 0, 1),
       (9111, 1002, 'STORED', '储值卡', 'SX', 2, 0, 0, 0, 0.9500, 1.0000, 1, 1, 1);

INSERT INTO mem_level (id, tenant_id, level_code, level_name, level_no, upgrade_type, upgrade_value, discount_rate, point_rate, is_default, status)
VALUES (9201, 1001, 'SILVER', '银卡会员', 1, 1, 0, 1.0000, 1.0000, 1, 1),
       (9202, 1001, 'GOLD', '金卡会员', 2, 1, 2000, 0.9500, 1.5000, 0, 1),
       (9211, 1002, 'SILVER', '银卡会员', 1, 1, 0, 1.0000, 1.0000, 1, 1);

INSERT INTO mem_setting (id, tenant_id, store_id, point_enable, point_rate, point_deduct_ratio, point_deduct_max_rate, balance_pay_enable, balance_pay_password, balance_discount, recharge_enable, recharge_min, birthday_gift, member_day, sms_notify)
VALUES (9301, 1001, 0, 1, 1.0000, 0.5000, 0.5000, 1, 0, 0.9500, 1, 100, 1, 0, 0),
       (9311, 1002, 0, 1, 1.0000, 0.5000, 0.5000, 1, 0, 0.9500, 1, 100, 1, 0, 0);

-- 会员
INSERT INTO mem_member (id, tenant_id, store_id, member_no, card_no, member_name, nickname, phone_cipher, phone_hash, gender, member_type_id, level_id, register_store_id, register_at, source, total_consume, consume_count, balance, gift_balance, points, status)
VALUES (9001, 1001, 101, 'M0001', 'XW0001', '陈先生', '陈先生', '13811110001', 'h1', 1, 9101, 9202, 101, DATEADD('DAY', -180, CURRENT_TIMESTAMP), 1, 6800, 32, 1200, 100, 980, 1),
       (9002, 1001, 101, 'M0002', 'XW0002', '林女士', '林女士', '13811110002', 'h2', 2, 9101, 9201, 101, DATEADD('DAY', -120, CURRENT_TIMESTAMP), 1, 3200, 18, 500, 0, 420, 1),
       (9003, 1001, 101, 'M0003', 'XW0003', '张先生', '张先生', '13811110003', 'h3', 1, 9102, 9201, 101, DATEADD('DAY', -90, CURRENT_TIMESTAMP), 1, 1500, 9, 0, 0, 150, 1),
       (9004, 1001, 101, 'M0004', 'XW0004', '王女士', '王女士', '13811110004', 'h4', 2, 9101, 9201, 101, DATEADD('DAY', -60, CURRENT_TIMESTAMP), 2, 880, 6, 300, 20, 88, 1),
       (9005, 1001, 101, 'M0005', 'XW0005', '刘先生', '刘先生', '13811110005', 'h5', 1, 9102, 9201, 101, DATEADD('DAY', -30, CURRENT_TIMESTAMP), 1, 260, 3, 0, 0, 26, 1),
       (9006, 1001, 101, 'M0006', 'XW0006', '赵女士', '赵女士', '13811110006', 'h6', 2, 9101, 9202, 101, DATEADD('DAY', -200, CURRENT_TIMESTAMP), 1, 12000, 58, 3000, 500, 2100, 1),
       (9007, 1001, 101, 'M0007', 'XW0007', '周先生', '周先生', '13811110007', 'h7', 1, 9102, 9201, 101, DATEADD('DAY', -15, CURRENT_TIMESTAMP), 3, 120, 2, 0, 0, 12, 1),
       (9008, 1001, 101, 'M0008', 'XW0008', '吴女士', '吴女士', '13811110008', 'h8', 2, 9102, 9201, 101, DATEADD('DAY', -7, CURRENT_TIMESTAMP), 2, 98, 1, 0, 0, 9, 1),
       (9021, 1001, 102, 'M0021', 'XW0021', '郑先生', '郑先生', '13811110021', 'h21', 1, 9101, 9201, 102, DATEADD('DAY', -45, CURRENT_TIMESTAMP), 1, 960, 5, 500, 0, 96, 1),
       (9022, 1001, 102, 'M0022', 'XW0022', '王女士', '王女士', '13811110022', 'h22', 2, 9102, 9201, 102, DATEADD('DAY', -20, CURRENT_TIMESTAMP), 1, 320, 2, 0, 0, 32, 1),
       (9201, 1002, 201, 'M0201', 'SX0201', '李女士', '李女士', '13822220001', 'h201', 2, 9111, 9211, 201, DATEADD('DAY', -80, CURRENT_TIMESTAMP), 1, 2600, 12, 800, 100, 260, 1),
       (9202, 1002, 201, 'M0202', 'SX0202', '何先生', '何先生', '13822220002', 'h202', 1, 9111, 9211, 201, DATEADD('DAY', -30, CURRENT_TIMESTAMP), 1, 900, 4, 300, 0, 90, 1);

-- 优惠券
INSERT INTO mem_coupon_template (id, tenant_id, store_id, template_code, coupon_name, coupon_type, face_value, discount_rate, threshold_amount, max_discount, valid_type, valid_days, total_qty, issued_qty, used_qty, per_limit, receive_type, apply_scope, stackable, status)
VALUES (9401, 1001, 0, 'CT100', '满100减20', 4, 20, 1.0000, 100, 20, 2, 30, 10000, 120, 18, 1, 1, 1, 0, 1),
       (9402, 1001, 0, 'CT200', '满200减50', 4, 50, 1.0000, 200, 50, 2, 30, 5000, 60, 6, 1, 2, 1, 0, 1),
       (9403, 1001, 0, 'CT080', '全场8折券', 2, 0, 0.8000, 0, 30, 2, 15, 2000, 30, 2, 1, 1, 1, 1, 1),
       (9411, 1002, 0, 'CT100', '满100减20', 4, 20, 1.0000, 100, 20, 2, 30, 5000, 20, 2, 1, 1, 1, 0, 1);

INSERT INTO mem_coupon (id, tenant_id, member_id, template_id, coupon_code, coupon_name, face_value, threshold_amount, status, receive_at, valid_start, valid_end, used_order_id, used_store_id, grant_source)
VALUES (9501, 1001, 9001, 9401, 'CP1001', '满100减20', 20, 100, 0, DATEADD('DAY', -5, CURRENT_TIMESTAMP), DATEADD('DAY', -5, CURRENT_TIMESTAMP), DATEADD('DAY', 25, CURRENT_TIMESTAMP), 0, 0, 2),
       (9502, 1001, 9001, 9402, 'CP1002', '满200减50', 50, 200, 0, DATEADD('DAY', -3, CURRENT_TIMESTAMP), DATEADD('DAY', -3, CURRENT_TIMESTAMP), DATEADD('DAY', 27, CURRENT_TIMESTAMP), 0, 0, 2),
       (9503, 1001, 9002, 9401, 'CP1003', '满100减20', 20, 100, 0, DATEADD('DAY', -2, CURRENT_TIMESTAMP), DATEADD('DAY', -2, CURRENT_TIMESTAMP), DATEADD('DAY', 28, CURRENT_TIMESTAMP), 0, 0, 2),
       (9504, 1001, 9003, 9403, 'CP1004', '全场8折券', 0, 0, 0, DATEADD('DAY', -1, CURRENT_TIMESTAMP), DATEADD('DAY', -1, CURRENT_TIMESTAMP), DATEADD('DAY', 14, CURRENT_TIMESTAMP), 0, 0, 2),
       (9505, 1001, 9006, 9402, 'CP1005', '满200减50', 50, 200, 1, DATEADD('DAY', -10, CURRENT_TIMESTAMP), DATEADD('DAY', -10, CURRENT_TIMESTAMP), DATEADD('DAY', 20, CURRENT_TIMESTAMP), 0, 101, 2),
       (9511, 1002, 9201, 9411, 'CP2001', '满100减20', 20, 100, 0, DATEADD('DAY', -2, CURRENT_TIMESTAMP), DATEADD('DAY', -2, CURRENT_TIMESTAMP), DATEADD('DAY', 28, CURRENT_TIMESTAMP), 0, 0, 2);

INSERT INTO mem_recharge_rule (id, tenant_id, store_id, rule_name, rule_type, recharge_amount, gift_amount, gift_ratio, gift_coupon_template_id, gift_points, per_limit, status)
VALUES (9601, 1001, 0, '满500赠50', 1, 500, 50, 0, 0, 0, 0, 1),
       (9602, 1001, 0, '满1000赠120', 1, 1000, 120, 0, 0, 0, 0, 1),
       (9611, 1002, 0, '满500赠50', 1, 500, 50, 0, 0, 0, 0, 1);

INSERT INTO mem_point_rule (id, tenant_id, store_id, rule_name, calc_type, point_value, exclude_discount, max_points, valid_months, status)
VALUES (9701, 1001, 0, '消费1元得1积分', 1, 1.0000, 0, 0, 12, 1),
       (9711, 1002, 0, '消费1元得1积分', 1, 1.0000, 0, 0, 12, 1);

-- 库存
INSERT INTO inv_supplier (id, tenant_id, store_id, supplier_code, supplier_name, contact_name, contact_phone, address, settle_type, bank_account, status)
VALUES (9801, 1001, 101, 'SUP001', '上海鲜蔬配送有限公司', '刘经理', '13900000001', '上海市闵行区', 1, '', 1),
       (9802, 1001, 101, 'SUP002', '华东肉类供应链', '陈经理', '13900000002', '上海市宝山区', 2, '', 1);

INSERT INTO inv_warehouse (id, tenant_id, store_id, warehouse_code, warehouse_name, warehouse_type, manager_user_id, allow_negative, is_default, status)
VALUES (9901, 1001, 101, 'WH01', '门店主仓', 1, 115, 0, 1, 1),
       (9902, 1001, 101, 'WH02', '吧台仓', 2, 115, 0, 0, 1),
       (9903, 1001, 102, 'WH01', '门店主仓', 1, 114, 0, 1, 1),
       (9911, 1002, 201, 'WH01', '门店主仓', 1, 211, 0, 1, 1);

INSERT INTO inv_material_type (id, tenant_id, parent_id, type_code, type_name, path, sort, status)
VALUES (10001, 1001, 0, 'VEG', '蔬菜', '/10001/', 1, 1),
       (10002, 1001, 0, 'MEAT', '肉类', '/10002/', 2, 1),
       (10003, 1001, 0, 'SAUCE', '调料', '/10003/', 3, 1),
       (10004, 1001, 0, 'DRINK', '酒水', '/10004/', 4, 1),
       (10101, 1002, 0, 'MEAT', '肉类', '/10101/', 1, 1);

INSERT INTO inv_material (id, tenant_id, store_id, material_code, material_name, type_id, unit_id, spec, cost_price, last_cost, safety_stock, max_stock, shelf_life_days, is_semi, status)
VALUES (11001, 1001, 101, 'M001', '鸡胸肉', 10002, 4002, 'kg', 12.5000, 12.5000, 10, 100, 3, 0, 1),
       (11002, 1001, 101, 'M002', '花生米', 10003, 4002, 'kg', 8.0000, 8.0000, 5, 50, 180, 0, 1),
       (11003, 1001, 101, 'M003', '黄瓜', 10001, 4002, 'kg', 3.5000, 3.5000, 5, 30, 5, 0, 1),
       (11004, 1001, 101, 'M004', '鸡蛋', 10001, 4002, 'kg', 10.0000, 10.0000, 10, 60, 20, 0, 1),
       (11005, 1001, 101, 'M005', '大米', 10003, 4002, 'kg', 5.0000, 5.0000, 20, 200, 365, 0, 1),
       (11006, 1001, 101, 'M006', '可乐罐', 10004, 4001, '罐', 2.5000, 2.5000, 24, 240, 365, 0, 1),
       (11007, 1001, 101, 'M007', '牛肉', 10002, 4002, 'kg', 45.0000, 45.0000, 8, 50, 3, 0, 1),
       (11008, 1001, 101, 'M008', '毛肚', 10002, 4002, 'kg', 38.0000, 38.0000, 5, 40, 2, 0, 1),
       (11009, 1001, 101, 'M009', '豆腐', 10001, 4002, 'kg', 3.0000, 3.0000, 5, 30, 2, 0, 1),
       (11010, 1001, 101, 'M010', '青菜', 10001, 4002, 'kg', 4.0000, 4.0000, 8, 40, 3, 0, 1),
       (11101, 1002, 201, 'M001', '牛肉', 10101, 4004, 'kg', 46.0000, 46.0000, 10, 60, 3, 0, 1),
       (11102, 1002, 201, 'M002', '毛肚', 10101, 4004, 'kg', 36.0000, 36.0000, 8, 50, 2, 0, 1);

INSERT INTO inv_stock (id, tenant_id, store_id, warehouse_id, material_id, qty, locked_qty, cost_price, amount)
VALUES (11201, 1001, 101, 9901, 11001, 45.000, 0, 12.5000, 562.50),
       (11202, 1001, 101, 9901, 11002, 18.000, 0, 8.0000, 144.00),
       (11203, 1001, 101, 9901, 11003, 6.000, 0, 3.5000, 21.00),
       (11204, 1001, 101, 9901, 11004, 30.000, 0, 10.0000, 300.00),
       (11205, 1001, 101, 9901, 11005, 120.000, 0, 5.0000, 600.00),
       (11206, 1001, 101, 9902, 11006, 48.000, 0, 2.5000, 120.00),
       (11207, 1001, 101, 9901, 11007, 9.000, 0, 45.0000, 405.00),
       (11208, 1001, 101, 9901, 11008, 4.000, 0, 38.0000, 152.00),
       (11209, 1001, 101, 9901, 11009, 12.000, 0, 3.0000, 36.00),
       (11210, 1001, 101, 9901, 11010, 8.000, 0, 4.0000, 32.00),
       (11221, 1002, 201, 9911, 11101, 30.000, 0, 46.0000, 1380.00),
       (11222, 1002, 201, 9911, 11102, 20.000, 0, 36.0000, 720.00);

INSERT INTO inv_dish_recipe (id, tenant_id, store_id, dish_id, sku_id, material_id, qty, loss_rate, unit_id, is_main, status)
VALUES (11301, 1001, 101, 8001, 0, 11001, 0.250, 0.0500, 4002, 1, 1),
       (11302, 1001, 101, 8001, 0, 11002, 0.050, 0.0200, 4002, 0, 1),
       (11303, 1001, 101, 8003, 0, 11009, 0.300, 0.0500, 4002, 1, 1),
       (11304, 1001, 101, 8007, 0, 11005, 0.200, 0.0200, 4002, 1, 1),
       (11305, 1001, 101, 8007, 0, 11004, 0.100, 0.0200, 4002, 0, 1),
       (11306, 1001, 101, 8010, 0, 11006, 1.000, 0.0000, 4001, 1, 1),
       (11307, 1001, 101, 8101, 0, 11007, 0.400, 0.0500, 4002, 1, 1),
       (11308, 1001, 101, 8005, 0, 11003, 0.200, 0.0500, 4002, 1, 1);

-- 营销
INSERT INTO mkt_promotion (id, tenant_id, store_id, promo_code, promo_name, promo_type, apply_scope, order_type, priority, stackable, member_only, start_at, end_at, weekdays, total_budget, used_budget, order_limit, status, audit_by, remark)
VALUES (12001, 1001, 0, 'P001', '满100减10', 3, 1, 1, 10, 0, 0, DATEADD('DAY', -30, CURRENT_TIMESTAMP), DATEADD('DAY', 60, CURRENT_TIMESTAMP), '', 100000, 3200, 0, 1, 0, '全场满减'),
       (12002, 1001, 0, 'P002', '招牌菜8折', 2, 3, 1, 20, 1, 0, DATEADD('DAY', -10, CURRENT_TIMESTAMP), DATEADD('DAY', 20, CURRENT_TIMESTAMP), '', 50000, 800, 0, 1, 0, '指定菜品折扣'),
       (12101, 1002, 0, 'P101', '火锅满200减30', 3, 1, 1, 10, 0, 0, DATEADD('DAY', -20, CURRENT_TIMESTAMP), DATEADD('DAY', 40, CURRENT_TIMESTAMP), '', 50000, 1200, 0, 1, 0, '全场满减');

INSERT INTO mkt_member_activity (id, tenant_id, store_id, activity_code, activity_name, activity_type, trigger_type, gift_type, coupon_template_id, gift_points, gift_balance, gift_discount, channel, start_at, end_at, per_limit, sent_count, convert_count, convert_amount, status)
VALUES (12201, 1001, 0, 'A001', '生日礼遇', 1, 1, 3, 9403, 0, 0, 0, 'SMS,WECHAT', DATEADD('DAY', -60, CURRENT_TIMESTAMP), DATEADD('DAY', 300, CURRENT_TIMESTAMP), 1, 120, 36, 8600, 1),
       (12202, 1001, 0, 'A002', '沉睡会员唤醒', 3, 2, 4, 9401, 0, 0, 0, 'SMS', DATEADD('DAY', -20, CURRENT_TIMESTAMP), DATEADD('DAY', 40, CURRENT_TIMESTAMP), 1, 300, 42, 12600, 1),
       (12211, 1002, 0, 'A101', '新客首单礼', 2, 1, 4, 9411, 0, 0, 0, 'WECHAT', DATEADD('DAY', -60, CURRENT_TIMESTAMP), DATEADD('DAY', 300, CURRENT_TIMESTAMP), 1, 80, 25, 3200, 1);

INSERT INTO mem_mall_goods (id, tenant_id, store_id, goods_code, goods_name, goods_type, dish_id, coupon_template_id, points_price, cash_price, stock_qty, exchanged_qty, per_limit, status)
VALUES (12301, 1001, 0, 'G001', '20元优惠券', 2, 0, 9401, 500, 0, 1000, 120, 1, 1),
       (12302, 1001, 0, 'G002', '招牌菜兑换券', 3, 8001, 0, 800, 0, 500, 66, 1, 1),
       (12303, 1001, 0, 'G003', '酸梅汤兑换券', 3, 8009, 0, 200, 0, 800, 240, 2, 1),
       (12311, 1002, 0, 'G101', '冰粉兑换券', 3, 8207, 0, 150, 0, 500, 30, 2, 1);

-- 企业挂账
INSERT INTO corp_account (id, tenant_id, store_id, corp_code, corp_name, contact_name, contact_phone, credit_limit, credit_used, settle_cycle, settle_day, discount_rate, invoice_title, tax_no, status, remark)
VALUES (13001, 1001, 101, 'C001', '上海云启科技有限公司', '陈经理', '13900000011', 5000, 680, 1, 1, 1.0000, '上海云启科技有限公司', '', 1, '月结客户'),
       (13002, 1001, 101, 'C002', '申城传媒股份有限公司', '周经理', '13900000012', 10000, 0, 1, 15, 0.9500, '申城传媒股份有限公司', '', 1, '协议客户'),
       (13011, 1002, 201, 'C101', '成都天府软件有限公司', '杨经理', '13900000021', 8000, 0, 1, 1, 1.0000, '成都天府软件有限公司', '', 1, '');

-- 设备与打印
INSERT INTO dev_printer (id, tenant_id, store_id, printer_code, printer_name, printer_type, connect_type, ip, port, sn, paper_width, template_id, station, copies, is_default, status)
VALUES (14001, 1001, 101, 'PR01', '前台小票机', 1, 2, '192.168.1.51', 9100, '', 58, 0, '前台', 1, 1, 1),
       (14002, 1001, 101, 'PR02', '后厨打印机', 1, 2, '192.168.1.52', 9100, '', 80, 0, '热菜档', 1, 0, 1),
       (14011, 1001, 102, 'PR01', '前台小票机', 1, 2, '192.168.2.51', 9100, '', 58, 0, '前台', 1, 1, 1),
       (14021, 1002, 201, 'PR01', '前台小票机', 1, 2, '192.168.3.51', 9100, '', 58, 0, '前台', 1, 1, 1);

INSERT INTO dev_device (id, tenant_id, store_id, device_code, device_name, device_type, os_info, app_version, ip, mac, status, remark)
VALUES (14101, 1001, 101, 'POS-01', '人民广场收银机', 1, 'Windows 11', '1.0.0', '192.168.1.50', '', 1, '主收银机'),
       (14102, 1001, 101, 'KDS-01', '后厨 KDS', 2, 'Android 12', '1.0.0', '192.168.1.60', '', 0, '待检修'),
       (14103, 1001, 102, 'POS-01', '滨江店收银机', 1, 'Windows 11', '1.0.0', '192.168.2.50', '', 1, ''),
       (14111, 1002, 201, 'POS-01', '春熙路收银机', 1, 'Android 13', '1.0.0', '192.168.3.50', '', 1, '');

-- 参数
INSERT INTO sys_config (id, tenant_id, store_id, config_group, config_key, config_value, value_type, is_encrypted, remark)
VALUES (15001, 1001, 0, 'scan_order', 'scan_order.enable', 'true', 3, 0, '扫码点餐开关'),
       (15002, 1001, 0, 'scan_order', 'scan_order.pay_first', 'false', 3, 0, '扫码点餐是否先付'),
       (15003, 1001, 0, 'print', 'print.auto_checkout', 'true', 3, 0, '结账自动打印小票'),
       (15004, 1001, 0, 'kds', 'kds.enable', 'true', 3, 0, '启用 KDS'),
       (15011, 1001, 0, 'o2o_auth', 'o2o_auth', '{"MEITUAN":{"shopId":"MT1001","status":1},"DOUYIN":{"shopId":"DY1001","status":1}}', 4, 0, '外卖平台授权'),
       (15012, 1001, 0, 'o2o_store_bind', 'o2o_store_bind', '{"MEITUAN":"101,102","DOUYIN":"101"}', 4, 0, '外卖平台门店绑定'),
       (15021, 1002, 0, 'scan_order', 'scan_order.enable', 'true', 3, 0, '扫码点餐开关'),
       (15022, 1002, 0, 'o2o_auth', 'o2o_auth', '{"MEITUAN":{"shopId":"MT2001","status":1}}', 4, 0, '外卖平台授权');

-- 外卖订单
INSERT INTO trade_o2o_order (id, tenant_id, store_id, business_date, platform, platform_order_no, platform_shop_id, order_id, platform_status, order_status, order_type, goods_amount, package_fee, delivery_fee, platform_discount, merchant_discount, commission_amount, payable_amount, settle_amount, receiver_name, receiver_phone, receiver_address, cancel_reason, reconcile_status)
VALUES (16001, 1001, 101, CURRENT_DATE, 'MEITUAN', 'MT20261213001', 'MT1001', 0, 'NEW', 0, 1, 68, 2, 5, 10, 0, 4.08, 65, 60.92, '刘女士', '13800001111', '南京东路 200 号', '', 0),
       (16002, 1001, 101, CURRENT_DATE, 'MEITUAN', 'MT20261213002', 'MT1001', 0, 'ACC', 1, 1, 96, 3, 5, 15, 0, 5.76, 89, 83.24, '陈先生', '13800001112', '九江路 50 号', '', 0),
       (16003, 1001, 101, CURRENT_DATE, 'DOUYIN', 'DY20261213001', 'DY1001', 0, 'COOKING', 2, 1, 52, 2, 4, 5, 0, 3.12, 53, 49.88, '王女士', '13800001113', '福州路 88 号', '', 0),
       (16004, 1001, 101, DATEADD('DAY', -1, CURRENT_DATE), 'MEITUAN', 'MT20261212001', 'MT1001', 0, 'DONE', 4, 1, 128, 4, 6, 20, 0, 7.68, 118, 110.32, '赵先生', '13800001114', '北京东路 10 号', '', 1),
       (16005, 1001, 101, DATEADD('DAY', -1, CURRENT_DATE), 'DOUYIN', 'DY20261212002', 'DY1001', 0, 'CANCEL', 5, 1, 45, 2, 4, 0, 0, 2.7, 51, 48.3, '孙女士', '13800001115', '天津路 22 号', '用户取消', 2),
       (16011, 1002, 201, CURRENT_DATE, 'MEITUAN', 'MT20261213011', 'MT2001', 0, 'NEW', 0, 1, 158, 4, 6, 25, 0, 9.48, 143, 133.52, '周先生', '13800002222', '红星路 3 段', '', 0);

-- 团购券
INSERT INTO trade_groupon_voucher (id, tenant_id, store_id, business_date, platform, voucher_code, voucher_name, groupon_id, face_amount, verify_amount, order_id, status, verify_by, reverse_reason, settle_amount, reconcile_status)
VALUES (16101, 1001, 101, CURRENT_DATE, 'MEITUAN', 'MTV20261213001', '100元代金券', 'G1001', 100, 100, 0, 1, 112, '', 92, 0),
       (16102, 1001, 101, CURRENT_DATE, 'DOUYIN', 'DYV20261213001', '双人套餐券', 'G2001', 128, 128, 0, 1, 112, '', 115, 0),
       (16103, 1001, 101, CURRENT_DATE, 'MEITUAN', 'MTV20261213002', '100元代金券', 'G1001', 100, 0, 0, 0, 0, '', 0, 0),
       (16111, 1002, 201, CURRENT_DATE, 'MEITUAN', 'MTV20261213011', '200元代金券', 'G3001', 200, 200, 0, 1, 212, '', 184, 0);

-- 预订与叫号
INSERT INTO biz_reservation (id, tenant_id, store_id, reservation_no, business_date, member_id, contact_name, contact_phone, reserve_at, guest_count, area_id, table_id, status, deposit_amount, deposit_status, source, sales_user_id, session_id, order_id, total_amount, remark, cancel_reason)
VALUES (17001, 1001, 101, 'R20261213001', CURRENT_DATE, 9001, '陈先生', '13811110001', DATEADD('HOUR', 4, CURRENT_TIMESTAMP), 6, 1012, 10107, 1, 100, 1, 1, 111, 0, 0, 0, '需要包间', ''),
       (17002, 1001, 101, 'R20261213002', CURRENT_DATE, 0, '黄女士', '13811119999', DATEADD('HOUR', 2, CURRENT_TIMESTAMP), 4, 1011, 10103, 1, 0, 0, 2, 0, 0, 0, 0, '靠窗', ''),
       (17011, 1002, 201, 'R20261213011', CURRENT_DATE, 9201, '李女士', '13822220001', DATEADD('HOUR', 3, CURRENT_TIMESTAMP), 4, 2011, 20102, 1, 0, 0, 1, 211, 0, 0, 0, '', '');

INSERT INTO biz_queue_ticket (id, tenant_id, store_id, ticket_no, queue_type, business_date, guest_count, status, order_id, call_times, take_at)
VALUES (17101, 1001, 101, 'Q001', 1, CURRENT_DATE, 2, 1, 0, 0, CURRENT_TIMESTAMP),
       (17102, 1001, 101, 'Q002', 1, CURRENT_DATE, 4, 0, 0, 0, CURRENT_TIMESTAMP);

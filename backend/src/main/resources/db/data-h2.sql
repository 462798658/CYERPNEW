INSERT INTO sys_tenant (id, tenant_code, tenant_name, short_name, industry_type, contact_name, contact_phone, status, isolation_mode, max_store, max_user, expire_at) VALUES
(1001, 'XWF', '鲜味坊餐饮集团', '鲜味坊', 1, '周总部', '13800000001', 1, 1, 10, 200, TIMESTAMPADD(YEAR, 1, CURRENT_TIMESTAMP)),
(1002, 'SXHG', '蜀香火锅有限公司', '蜀香火锅', 3, '李经理', '13800000002', 1, 1, 10, 100, TIMESTAMPADD(YEAR, 1, CURRENT_TIMESTAMP));

INSERT INTO sys_tenant_plan (id, plan_code, plan_name, price, billing_cycle, max_store, max_user, max_dish, status) VALUES
(1, 'STD', '标准版', 2999.00, 2, 10, 200, 1000, 1),
(2, 'PRO', '专业版', 5999.00, 2, 30, 500, 5000, 1);

INSERT INTO sys_region (id, tenant_id, parent_id, region_code, region_name, region_level, sort) VALUES
(11, 1001, 0, 'SH', '上海大区', 1, 1),
(12, 1001, 11, 'SH-PD', '浦东商圈', 3, 2),
(21, 1002, 0, 'CD', '成都大区', 1, 1);

INSERT INTO sys_store (id, tenant_id, region_id, store_code, store_name, store_type, business_mode, service_mode, status, province, city, district, address, phone, business_hours) VALUES
(101, 1001, 12, 'SH001', '人民广场店', 1, 3, 2, 1, '上海市', '上海市', '黄浦区', '南京西路100号', '021-60000001', '10:00-22:00'),
(102, 1001, 12, 'SH002', '滨江店', 1, 3, 2, 1, '上海市', '上海市', '浦东新区', '滨江大道200号', '021-60000002', '10:00-22:00'),
(103, 1001, 11, 'SH003', '徐汇店', 2, 3, 1, 1, '上海市', '上海市', '徐汇区', '漕溪北路300号', '021-60000003', '07:00-21:00'),
(201, 1002, 21, 'CD001', '春熙路店', 3, 3, 2, 1, '四川省', '成都市', '锦江区', '春熙路1号', '028-80000001', '11:00-23:00'),
(202, 1002, 21, 'CD002', '天府店', 3, 3, 2, 1, '四川省', '成都市', '高新区', '天府大道88号', '028-80000002', '11:00-23:00');

INSERT INTO biz_pay_method (id, tenant_id, method_code, method_name, pay_type, sort) VALUES
(301, 1001, 'CASH', '现金', 1, 1),
(302, 1001, 'WECHAT', '微信支付', 2, 2),
(303, 1001, 'ALIPAY', '支付宝', 3, 3),
(304, 1001, 'BANK', '银行卡', 4, 4),
(305, 1001, 'MEMBER', '会员储值', 5, 5),
(306, 1001, 'CREDIT', '企业挂账', 6, 6);

INSERT INTO sys_common_remark (id, tenant_id, remark_type, content, sort) VALUES
(501, 1001, 'order', '少辣', 1), (502, 1001, 'order', '不要香菜', 2), (503, 1001, 'order', '打包', 3);

INSERT INTO biz_area (id, tenant_id, store_id, area_code, area_name, area_type, min_charge, sort) VALUES
(1011, 1001, 101, 'A', '大厅', 1, 0, 1),
(1012, 1001, 101, 'B', '包间', 2, 200, 2),
(1013, 1001, 101, 'C', '外摆', 3, 0, 3),
(1021, 1001, 102, 'A', '大厅', 1, 0, 1),
(1022, 1001, 102, 'B', '包间', 2, 200, 2),
(1031, 1001, 103, 'A', '快餐厅', 1, 0, 1),
(2011, 1002, 201, 'A', '大厅', 1, 0, 1),
(2012, 1002, 201, 'B', '包间', 2, 300, 2),
(2021, 1002, 202, 'A', '大厅', 1, 0, 1);

INSERT INTO biz_surcharge (id, tenant_id, store_id, surcharge_name, surcharge_type, rate, amount, status) VALUES
(701, 1001, 0, '餐位费', 1, 0, 2.00, 1),
(702, 1001, 0, '包间服务费', 2, 0.0500, 0, 1),
(703, 1002, 0, '餐位费', 1, 0, 2.00, 1);

INSERT INTO biz_table_type (id, tenant_id, type_name, sort) VALUES
(20001, 1001, '圆桌', 1), (20002, 1001, '方桌', 2), (20003, 1001, '卡座', 3),
(20101, 1002, '圆桌', 1), (20102, 1002, '方桌', 2), (20103, 1002, '卡座', 3);

INSERT INTO biz_table (id, tenant_id, store_id, area_id, table_code, table_name, seat_count, table_type, table_type_id, min_charge, status, sort) VALUES
(10101, 1001, 101, 1011, 'A01', 'A01 四人桌', 4, 1, 20002, 0, 1, 1),
(10102, 1001, 101, 1011, 'A02', 'A02 四人桌', 4, 1, 20002, 0, 1, 2),
(10103, 1001, 101, 1011, 'A03', 'A03 六人桌', 6, 1, 20001, 0, 1, 3),
(10104, 1001, 101, 1011, 'A04', 'A04 双人桌', 2, 1, 20002, 0, 1, 4),
(10105, 1001, 101, 1012, 'B01', 'B01 包间', 10, 2, 20001, 200, 1, 5),
(10106, 1001, 101, 1012, 'B02', 'B02 包间', 12, 2, 20001, 300, 1, 6),
(10107, 1001, 101, 1013, 'C01', 'C01 外摆桌', 4, 3, 20002, 0, 1, 7),
(10108, 1001, 101, 1013, 'C02', 'C02 外摆桌', 4, 3, 20002, 0, 1, 8),
(10201, 1001, 102, 1021, 'A01', 'A01 四人桌', 4, 1, 20002, 0, 1, 1),
(10202, 1001, 102, 1021, 'A02', 'A02 六人桌', 6, 1, 20001, 0, 1, 2),
(10203, 1001, 102, 1022, 'B01', 'B01 包间', 12, 2, 20001, 300, 1, 3),
(10301, 1001, 103, 1031, 'F01', 'F01 吧台', 2, 1, 20003, 0, 1, 1),
(10302, 1001, 103, 1031, 'F02', 'F02 四人桌', 4, 1, 20002, 0, 1, 2),
(20101, 1002, 201, 2011, 'A01', 'A01 火锅桌', 6, 1, 20101, 0, 1, 1),
(20102, 1002, 201, 2011, 'A02', 'A02 火锅桌', 8, 1, 20101, 0, 1, 2),
(20103, 1002, 201, 2012, 'B01', 'B01 包间', 12, 2, 20101, 300, 1, 3),
(20201, 1002, 202, 2021, 'A01', 'A01 火锅桌', 6, 1, 20101, 0, 1, 1);

INSERT INTO prod_unit (id, tenant_id, store_id, unit_code, unit_name, sort_no) VALUES
(4001, 1001, 0, 'FEN', '份', 1), (4002, 1001, 0, 'GE', '个', 2), (4003, 1001, 0, 'BEI', '杯', 3),
(4004, 1001, 0, 'JIN', '斤', 4), (4005, 1001, 0, 'PING', '瓶', 5), (4006, 1001, 0, 'LI', '例', 6),
(4007, 1001, 0, 'JIAN', '件', 7), (4008, 1001, 0, 'ZHI', '只', 8), (4009, 1001, 0, 'WEI', '位', 9),
(4010, 1001, 0, 'HU', '壶', 10), (4011, 1001, 0, 'DA', '打', 11), (4012, 1001, 0, 'HE', '盒', 12),
(4013, 1001, 101, 'TAO', '套', 13),
(4021, 1002, 0, 'FEN', '份', 1), (4022, 1002, 0, 'PING', '瓶', 2), (4023, 1002, 0, 'GUO', '锅', 3);

INSERT INTO prod_category (id, tenant_id, category_code, category_name, category_type, parent_id,
                           category_level, category_path, source, sort) VALUES
(2001, 1001, 'HOT', '热菜', 1, 0, 1, '0', 1, 1),
(2002, 1001, 'COLD', '凉菜', 1, 0, 1, '0', 1, 2),
(2003, 1001, 'STAPLE', '主食', 1, 0, 1, '0', 1, 3),
(2004, 1001, 'DRINK', '饮品', 1, 0, 1, '0', 1, 4),
(2005, 1001, 'COMBO', '套餐', 2, 0, 1, '0', 1, 5),
(2101, 1001, 'HOT-STIR', '炒菜', 1, 2001, 2, '0/2001', 1, 1),
(2102, 1001, 'HOT-SOUP', '汤羹', 1, 2001, 2, '0/2001', 1, 2),
(2103, 1001, 'DRINK-TEA', '茶饮', 1, 2004, 2, '0/2004', 1, 1),
(2006, 1002, 'HOTPOT', '火锅', 1, 0, 1, '0', 1, 1);

INSERT INTO prod_dish (id, tenant_id, category_id, dish_code, dish_name, dish_type, sale_price, member_price, cost_price, unit_id, kitchen_type, sort) VALUES
(8001, 1001, 2001, 'D001', '宫保鸡丁', 1, 38.00, 35.00, 15.5000, 4001, '热菜', 1),
(8002, 1001, 2001, 'D002', '鱼香肉丝', 1, 32.00, 29.00, 12.8000, 4001, '热菜', 2),
(8003, 1001, 2001, 'D003', '麻婆豆腐', 1, 26.00, 24.00, 8.5000, 4001, '热菜', 3),
(8004, 1001, 2001, 'D004', '红烧肉', 1, 58.00, 54.00, 26.0000, 4001, '热菜', 4),
(8005, 1001, 2002, 'D005', '拍黄瓜', 1, 16.00, 15.00, 4.2000, 4001, '凉菜', 5),
(8006, 1001, 2002, 'D006', '口水鸡', 1, 36.00, 33.00, 14.0000, 4001, '凉菜', 6),
(8007, 1001, 2003, 'D007', '米饭', 1, 3.00, 3.00, 0.6000, 4002, '主食', 7),
(8008, 1001, 2003, 'D008', '蛋炒饭', 1, 18.00, 16.00, 5.8000, 4001, '主食', 8),
(8009, 1001, 2004, 'D009', '可乐', 1, 6.00, 6.00, 2.0000, 4003, '饮品', 9),
(8010, 1001, 2004, 'D010', '酸梅汤', 1, 8.00, 7.00, 2.4000, 4003, '饮品', 10),
(8011, 1001, 2005, 'D011', '双人套餐', 2, 128.00, 118.00, 52.0000, 4001, '套餐', 11),
(8012, 1001, 2002, 'D012', '凉拌木耳', 1, 18.00, 16.00, 5.0000, 4001, '凉菜', 12);

INSERT INTO prod_dish (id, tenant_id, category_id, dish_code, dish_name, dish_type, sale_price, member_price, cost_price, unit_id, kitchen_type, sort) VALUES
(8101, 1002, 2006, 'H001', '麻辣牛油锅底', 1, 58.00, 55.00, 20.0000, 4001, '火锅', 1),
(8102, 1002, 2006, 'H002', '鸳鸯锅底', 1, 48.00, 46.00, 16.0000, 4001, '火锅', 2),
(8103, 1002, 2006, 'H003', '精品肥牛', 1, 48.00, 45.00, 24.0000, 4001, '火锅', 3),
(8104, 1002, 2006, 'H004', '毛肚', 1, 42.00, 39.00, 20.0000, 4001, '火锅', 4),
(8105, 1002, 2006, 'H005', '虾滑', 1, 38.00, 35.00, 18.0000, 4001, '火锅', 5),
(8106, 1002, 2004, 'H006', '酸梅汤', 1, 8.00, 8.00, 2.4000, 4003, '饮品', 6);

UPDATE prod_dish SET pinyin_code = 'gbjd', unit_name = '份', member_price2 = 33.00, member_price3 = 30.00,
                     description = '花生鸡丁，微辣鲜香', attr_recommend = 1 WHERE id = 8001;
UPDATE prod_dish SET pinyin_code = 'yxrs', unit_name = '份', member_price2 = 27.00, member_price3 = 25.00,
                     description = '经典川味，酸甜微辣' WHERE id = 8002;
UPDATE prod_dish SET pinyin_code = 'mpdf', unit_name = '份', member_price2 = 22.00, member_price3 = 20.00 WHERE id = 8003;
UPDATE prod_dish SET pinyin_code = 'hsr', unit_name = '份', member_price2 = 50.00, member_price3 = 46.00,
                     attr_recommend = 1 WHERE id = 8004;
UPDATE prod_dish SET pinyin_code = 'phg', unit_name = '份', member_price2 = 14.00, member_price3 = 12.00 WHERE id = 8005;
UPDATE prod_dish SET pinyin_code = 'ksj', unit_name = '份', member_price2 = 30.00, member_price3 = 28.00 WHERE id = 8006;
UPDATE prod_dish SET pinyin_code = 'mf', unit_name = '碗', member_price2 = 3.00, member_price3 = 3.00 WHERE id = 8007;
UPDATE prod_dish SET pinyin_code = 'dcf', unit_name = '份', member_price2 = 15.00, member_price3 = 13.00 WHERE id = 8008;
UPDATE prod_dish SET pinyin_code = 'kl', unit_name = '杯', member_price2 = 6.00, member_price3 = 6.00 WHERE id = 8009;
UPDATE prod_dish SET pinyin_code = 'smt', unit_name = '杯', member_price2 = 7.00, member_price3 = 6.00 WHERE id = 8010;
UPDATE prod_dish SET pinyin_code = 'srct', unit_name = '份', member_price2 = 110.00, member_price3 = 100.00 WHERE id = 8011;
UPDATE prod_dish SET pinyin_code = 'lbme', unit_name = '份', member_price2 = 15.00, member_price3 = 13.00 WHERE id = 8012;
UPDATE prod_dish SET pinyin_code = 'mlygd', unit_name = '锅', member_price2 = 52.00, member_price3 = 50.00 WHERE id = 8101;
UPDATE prod_dish SET pinyin_code = 'yyg', unit_name = '锅', member_price2 = 44.00, member_price3 = 42.00 WHERE id = 8102;
UPDATE prod_dish SET pinyin_code = 'jpfn', unit_name = '份', member_price2 = 42.00, member_price3 = 40.00 WHERE id = 8103;
UPDATE prod_dish SET pinyin_code = 'md', unit_name = '份', member_price2 = 36.00, member_price3 = 34.00 WHERE id = 8104;
UPDATE prod_dish SET pinyin_code = 'xh', unit_name = '份', member_price2 = 33.00, member_price3 = 30.00 WHERE id = 8105;
UPDATE prod_dish SET pinyin_code = 'smt', unit_name = '杯', member_price2 = 8.00, member_price3 = 8.00 WHERE id = 8106;

INSERT INTO dish_badge (id, tenant_id, store_id, badge_name, display_type, image_url, source_type, status) VALUES
(4401, 1001, 0, '招牌菜', 1, '/api/files/badge/badge-sample.png', 1, 1),
(4402, 1001, 0, '新菜', 2, '', 1, 1),
(4403, 1001, 0, '推荐菜', 2, '', 1, 1),
(4404, 1001, 0, '美食菜系', 2, '', 2, 1),
(4411, 1002, 0, '招牌菜', 2, '', 1, 1);

INSERT INTO dish_badge_relation (id, tenant_id, badge_id, dish_id) VALUES
(4501, 1001, 4401, 8001),
(4502, 1001, 4401, 8004),
(4503, 1001, 4402, 8012),
(4504, 1001, 4403, 8011);

INSERT INTO biz_output_station (id, tenant_id, store_id, station_code, station_name, status) VALUES
(4601, 1001, 0, 'HOT', '热菜档口', 1),
(4602, 1001, 0, 'COLD', '凉菜档口', 1),
(4603, 1001, 0, 'PASTRY', '面点档口', 1),
(4604, 1001, 0, 'DRINK', '饮品档口', 1),
(4605, 1001, 101, 'HOTPOT', '火锅档口', 1),
(4611, 1002, 0, 'HOT', '热菜档口', 1);

INSERT INTO eat_way_group (id, tenant_id, store_id, group_name, sort_no, status) VALUES
(4701, 1001, 0, '粤菜', 1, 1),
(4702, 1001, 0, '川菜', 2, 1),
(4703, 1001, 0, '主食', 3, 1),
(4704, 1001, 101, '本店推荐', 4, 1),
(4711, 1002, 0, '锅底吃法', 1, 1);

INSERT INTO eat_way (id, tenant_id, store_id, group_id, eat_way_name, add_type, add_amount,
                     output_station_id, sort_no, global_sort, status) VALUES
(4721, 1001, 0, 4701, '清淡', 'none', 0, 4601, 1, 1, 1),
(4722, 1001, 0, 4701, '去盐', 'none', 0, 4601, 2, 2, 1),
(4723, 1001, 0, 4701, '清蒸', 'none', 0, 4601, 3, 3, 1),
(4724, 1001, 0, 4701, '红烧', 'whole', 5.00, 4601, 4, 4, 1),
(4725, 1001, 0, 4702, '麻辣', 'none', 0, 4601, 1, 5, 1),
(4726, 1001, 0, 4702, '微辣', 'none', 0, 4601, 2, 6, 1),
(4727, 1001, 0, 4702, '加量', 'quantity', 3.00, 4603, 3, 7, 1),
(4728, 1001, 0, 4703, '免葱', 'none', 0, 4602, 1, 8, 1),
(4729, 1001, 101, 4704, '加芝士', 'whole', 6.00, 4605, 1, 9, 1),
(4731, 1002, 0, 4711, '清汤', 'none', 0, 4611, 1, 1, 1);

INSERT INTO must_order_plan (id, tenant_id, store_id, plan_name, channels, time_type, start_at, end_at,
                             all_area, area_ids, order_type, rule_type, check_order, check_settle, status) VALUES
(4801, 1001, 0, '每人必点蘸料', 'POS_DINE_IN,POS_FAST_FOOD,SCAN_DINE_IN', 1, NULL, NULL, 1, '', 1, 1, 1, 1, 1),
(4802, 1001, 101, '包间必点招牌菜', 'SCAN_DINE_IN', 2, TIMESTAMP '2026-12-01 00:00:00', TIMESTAMP '2027-06-30 23:59:59',
 0, '1012', 2, 1, 0, 1, 1),
(4803, 1001, 0, '元旦必点套餐', 'POS_DINE_IN,SCAN_DINE_IN,SCAN_TAKEOUT', 2,
 TIMESTAMP '2027-01-01 00:00:00', TIMESTAMP '2027-01-03 23:59:59', 1, '', 2, 1, 1, 0, 1),
(4804, 1001, 0, '圣诞必点饮品', 'SCAN_DINE_IN', 1, NULL, NULL, 1, '', 2, 1, 1, 1, 0);

INSERT INTO must_order_plan_dish (id, tenant_id, plan_id, dish_id, dish_name, unit_name, spec_summary, qty, sort_no) VALUES
(4811, 1001, 4801, 8007, '米饭', '碗', '', 1, 1),
(4812, 1001, 4801, 8009, '可乐', '杯', '', 1, 2),
(4821, 1001, 4802, 8004, '红烧肉', '份', '', 1, 1),
(4831, 1001, 4803, 8011, '双人套餐', '份', '大份/小份', 1, 1),
(4841, 1001, 4804, 8010, '酸梅汤', '杯', '', 2, 1),
(4851, 1001, 4801, 8005, '拍黄瓜', '份', '', 2, 3);

INSERT INTO prod_spec_dict (id, tenant_id, store_id, spec_name, sort) VALUES
(4105, 1001, 0, '标准', 0), (4101, 1001, 0, '大份', 1), (4102, 1001, 0, '中份', 2),
(4103, 1001, 0, '小份', 3), (4104, 1001, 0, '半份', 4), (4106, 1001, 0, '美食广场分量', 5),
(4121, 1001, 101, '单人份', 6),
(4111, 1002, 0, '大锅', 1), (4112, 1002, 0, '小锅', 2);

INSERT INTO prod_practice_group (id, tenant_id, store_id, group_name, allow_modify_qty, sort, status) VALUES
(4301, 1001, 0, '辣度', 0, 1, 1),
(4302, 1001, 0, '做法', 0, 2, 1),
(4303, 1001, 0, '锅底', 0, 3, 1),
(4304, 1001, 0, '加料', 1, 4, 1),
(4311, 1001, 101, '本店特调', 1, 1, 1),
(4321, 1002, 0, '锅底', 0, 1, 1);

INSERT INTO prod_practice (id, tenant_id, store_id, group_id, practice_category, practice_name, add_type, add_amount,
                           pos_code, group_sort, global_sort, sort) VALUES
(4201, 1001, 0, 4301, '辣度', '不辣', 0, 0, 'LD01', 1, 1, 1),
(4202, 1001, 0, 4301, '辣度', '微辣', 0, 0, 'LD02', 2, 2, 2),
(4203, 1001, 0, 4301, '辣度', '中辣', 0, 0, 'LD03', 3, 3, 3),
(4204, 1001, 0, 4301, '辣度', '超辣', 0, 0, 'LD04', 4, 4, 4),
(4205, 1001, 0, 4302, '做法', '少油', 0, 0, 'ZF01', 1, 5, 1),
(4206, 1001, 0, 4302, '做法', '免葱', 0, 0, 'ZF02', 2, 6, 2),
(4207, 1001, 0, 4302, '做法', '加辣', 1, 1.00, 'ZF03', 3, 7, 3),
(4208, 1001, 0, 4303, '锅底', '清汤锅底', 1, 6.00, 'GD01', 1, 8, 1),
(4209, 1001, 0, 4303, '锅底', '鸳鸯锅底', 1, 8.00, 'GD02', 2, 9, 2),
(4210, 1001, 0, 4304, '加料', '加花生', 1, 2.00, 'JL01', 1, 10, 1),
(4213, 1001, 0, 4302, '做法', '免蒜', 2, 1.00, 'ZF04', 4, 11, 4),
(4214, 1001, 101, 4311, '本店特调', '少冰', 0, 0, '', 1, 12, 1),
(4211, 1002, 0, 4321, '锅底', '麻辣锅底', 0, 0, 'GD11', 1, 1, 1),
(4212, 1002, 0, 4321, '锅底', '清汤锅底', 0, 0, 'GD12', 2, 2, 2);

INSERT INTO prod_dish_practice_group (id, tenant_id, dish_id, group_name, required_flag, max_select, sort) VALUES
(50001, 1001, 8001, '辣度', 1, 1, 1),
(50002, 1001, 8001, '做法', 0, 2, 2),
(50011, 1001, 8008, '做法', 0, 1, 1),
(50021, 1002, 8101, '锅底', 1, 1, 1);

INSERT INTO prod_dish_practice_item (id, tenant_id, group_id, practice_id, practice_name, add_type, add_amount, is_default, sort) VALUES
(51001, 1001, 50001, 4201, '不辣', 0, 0, 0, 1),
(51002, 1001, 50001, 4202, '微辣', 0, 0, 1, 2),
(51003, 1001, 50001, 4204, '超辣', 0, 0, 0, 3),
(51004, 1001, 50002, 4205, '少油', 0, 0, 0, 1),
(51005, 1001, 50002, 4206, '免葱', 0, 0, 0, 2),
(51006, 1001, 50002, 4210, '加花生', 1, 2.00, 0, 3),
(51011, 1001, 50011, 4205, '少油', 0, 0, 0, 1),
(51012, 1001, 50011, 4206, '免葱', 0, 0, 0, 2),
(51021, 1002, 50021, 4211, '麻辣锅底', 0, 0, 1, 1),
(51022, 1002, 50021, 4212, '清汤锅底', 0, 0, 0, 2);

INSERT INTO prod_dish_spec (id, tenant_id, dish_id, spec_id, spec_name, default_qty, price, member_price1, member_price2, member_price3, status, sort) VALUES
(52001, 1001, 8001, 4101, '大份', 1, 48.00, 45.00, 43.00, 40.00, 1, 1),
(52002, 1001, 8001, 4103, '小份', 1, 28.00, 26.00, 24.00, 22.00, 1, 2),
(52003, 1001, 8004, 4101, '大份', 1, 68.00, 64.00, 60.00, 56.00, 1, 1),
(52004, 1001, 8004, 4103, '小份', 1, 38.00, 35.00, 33.00, 30.00, 1, 2),
(52005, 1001, 8008, 4102, '中份', 1, 18.00, 16.00, 15.00, 13.00, 1, 1),
(52006, 1001, 8008, 4104, '半份', 1, 10.00, 9.00, 8.00, 7.00, 1, 2);

INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_price, member_price, sale_status, sold_out)
SELECT 30000 + id, tenant_id, 101, id, sale_price, member_price, 1, 0 FROM prod_dish WHERE tenant_id = 1001;
INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_price, member_price, sale_status, sold_out)
SELECT 31000 + id, tenant_id, 102, id, sale_price, member_price, 1, 0 FROM prod_dish WHERE tenant_id = 1001;
INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_price, member_price, sale_status, sold_out)
SELECT 32000 + id, tenant_id, 103, id, sale_price, member_price, 1, 0 FROM prod_dish WHERE tenant_id = 1001;
INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_price, member_price, sale_status, sold_out)
SELECT 33000 + id, tenant_id, 201, id, sale_price, member_price, 1, 0 FROM prod_dish WHERE tenant_id = 1002;
INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_price, member_price, sale_status, sold_out)
SELECT 34000 + id, tenant_id, 202, id, sale_price, member_price, 1, 0 FROM prod_dish WHERE tenant_id = 1002;

UPDATE prod_dish SET image_url = '/api/files/dish/D001.png', banner_image_url = '/api/files/dish/D001-banner.png' WHERE id = 8001;
UPDATE prod_dish SET image_url = '/api/files/dish/D002.png', banner_image_url = '/api/files/dish/D002-banner.png' WHERE id = 8002;
UPDATE prod_dish SET image_url = '/api/files/dish/D004.png', banner_image_url = '/api/files/dish/D004-banner.png',
                     hq_locked = 1 WHERE id = 8004;
UPDATE prod_dish SET image_url = '/api/files/dish/D005.png', banner_image_url = '/api/files/dish/D005-banner.png' WHERE id = 8005;
UPDATE prod_dish SET image_url = '/api/files/dish/D006.png', banner_image_url = '/api/files/dish/D006-banner.png' WHERE id = 8006;
UPDATE prod_dish SET image_url = '/api/files/dish/D008.png', banner_image_url = '/api/files/dish/D008-banner.png' WHERE id = 8008;
UPDATE prod_dish SET image_url = '/api/files/dish/D009.png', banner_image_url = '/api/files/dish/D009-banner.png' WHERE id = 8009;
UPDATE prod_dish SET image_url = '/api/files/dish/D011.png', banner_image_url = '/api/files/dish/D011-banner.png' WHERE id = 8011;
UPDATE prod_dish SET image_url = '/api/files/dish/H001.png', banner_image_url = '/api/files/dish/H001-banner.png' WHERE id = 8101;

INSERT INTO prod_dish (id, tenant_id, store_id, category_id, dish_code, dish_name, pinyin_code, dish_type,
                       sale_price, member_price, member_price2, member_price3, cost_price, unit_id, unit_name,
                       description, min_qty, step_qty, attr_recommend, status, sort)
VALUES (8021, 1001, 101, 2004, 'S001', '门店特调柠檬茶', 'mdtlnmc', 1, 12.00, 11.00, 11.00, 10.00, 3.2000, 4003, '杯',
        '本店现制，冰爽解腻', 1, 1, 1, 1, 13);

INSERT INTO prod_store_dish (id, tenant_id, store_id, dish_id, sale_price, member_price, sale_status, sold_out)
VALUES (39901, 1001, 101, 8021, 12.00, 11.00, 1, 0);

INSERT INTO prod_combo (id, tenant_id, store_id, combo_name, category_id, combo_type, price, member_price1, member_price2,
                        member_price3, unit, channel, pos_code, pinyin_code, commission_type, commission_value, cost_price,
                        order_limit, sale_weekdays, sale_time_slots, display_channels, image_url, banner_url,
                        attr_discount, attr_min_consume, attr_point, attr_gift, attr_recommend, attr_gift_balance,
                        status, hq_locked, sort) VALUES
(61001, 1001, 0, '99元双人套餐', 2005, 1, 99.00, 95.00, 92.00, 89.00, '份', 'offline', 'TC099', '99YSRSCT', 0, 0.00, 45.00,
        0, '1111111', '[{"start":"00:00","end":"23:59"}]', 'pos,scan,pad,staff', '/api/files/dish/D011.png', '/api/files/dish/D011-banner.png',
        1, 1, 1, 1, 0, 1, 1, 1, 1),
(61002, 1001, 0, '199元家庭套餐', 2005, 2, 199.00, 189.00, 185.00, 179.00, '份', 'offline', 'TC199', '199YJJTCT', 2, 5.00, 88.00,
        2, '1111100', '[{"start":"10:00","end":"14:00"},{"start":"17:00","end":"21:00"}]', 'pos,pad', '/api/files/dish/D004.png', '/api/files/dish/D004-banner.png',
        1, 1, 1, 1, 1, 1, 1, 1, 2),
(61003, 1001, 101, '门店午市套餐', 2005, 2, 58.00, 55.00, 0.00, 0.00, '份', 'offline', 'MDWSTC', 'MDWSTC', 0, 0.00, 26.00,
        0, '1111111', '[{"start":"10:30","end":"14:00"}]', 'pos,scan,pad,staff', '/api/files/dish/D008.png', '',
        1, 1, 1, 1, 0, 1, 1, 0, 3),
(61004, 1001, 0, '节日限定套餐', 2005, 1, 168.00, 0.00, 0.00, 0.00, '份', 'offline', 'JRXDT', 'JRXDT', 0, 0.00, 70.00,
        0, '1111111', '[{"start":"00:00","end":"23:59"}]', 'pos,scan,pad,staff', '', '',
        1, 1, 1, 1, 0, 1, 2, 1, 4);

INSERT INTO combo_group (id, tenant_id, combo_id, group_name, select_count, repeat_allowed, select_mode, sort) VALUES
(62001, 1001, 61001, '固定菜品', 4, 0, 'qty', 1),
(62002, 1001, 61002, '主菜组', 1, 0, 'qty', 1),
(62003, 1001, 61002, '饮品组', 2, 0, 'qty', 2),
(62004, 1001, 61003, '主食组', 1, 0, 'qty', 1),
(62005, 1001, 61003, '小菜组', 1, 0, 'qty', 2),
(62006, 1001, 61004, '固定菜品', 3, 0, 'qty', 1);

INSERT INTO combo_item (id, tenant_id, combo_id, group_id, dish_id, spec_id, spec_name, quantity, unit, price,
                        add_price, reduce_price, is_required, sort) VALUES
(63001, 1001, 61001, 62001, 8001, 4101, '大份', 1, '份', 48.00, 0, 0, 1, 1),
(63002, 1001, 61001, 62001, 8007, 0, '', 2, '碗', 3.00, 0, 0, 1, 2),
(63003, 1001, 61001, 62001, 8010, 0, '', 1, '杯', 8.00, 0, 0, 1, 3),
(63011, 1001, 61002, 62002, 8004, 0, '', 1, '份', 58.00, 10.00, 0, 0, 1),
(63012, 1001, 61002, 62002, 8006, 0, '', 1, '份', 36.00, 0, 0, 0, 2),
(63013, 1001, 61002, 62002, 8002, 0, '', 1, '份', 32.00, 0, 5.00, 0, 3),
(63014, 1001, 61002, 62003, 8009, 0, '', 2, '杯', 6.00, 0, 0, 0, 1),
(63015, 1001, 61002, 62003, 8010, 0, '', 2, '杯', 8.00, 0, 0, 0, 2),
(63021, 1001, 61003, 62004, 8008, 0, '', 1, '份', 18.00, 0, 0, 1, 1),
(63022, 1001, 61003, 62004, 8007, 0, '', 1, '碗', 3.00, 0, 0, 0, 2),
(63023, 1001, 61003, 62005, 8005, 0, '', 1, '份', 16.00, 0, 0, 0, 1),
(63024, 1001, 61003, 62005, 8012, 0, '', 1, '份', 18.00, 0, 0, 0, 2),
(63031, 1001, 61004, 62006, 8001, 0, '', 1, '份', 38.00, 0, 0, 1, 1),
(63032, 1001, 61004, 62006, 8004, 0, '', 1, '份', 58.00, 0, 0, 1, 2),
(63033, 1001, 61004, 62006, 8010, 0, '', 1, '杯', 8.00, 0, 0, 1, 3);

INSERT INTO mem_type (id, tenant_id, type_code, type_name, discount_rate) VALUES
(9101, 1001, 'NORMAL', '普通会员', 1.0000),
(9102, 1001, 'SILVER', '银卡会员', 0.9500),
(9103, 1001, 'GOLD', '金卡会员', 0.9000),
(9111, 1002, 'NORMAL', '普通会员', 1.0000);

INSERT INTO mem_member (id, tenant_id, card_no, member_name, phone, level_id, balance, gift_balance, points, total_consume, visit_count, register_store_id) VALUES
(9001, 1001, 'M0001', '陈先生', '13900000001', 9103, 1200.00, 100.00, 860, 8600.00, 18, 101),
(9002, 1001, 'M0002', '林女士', '13900000002', 9102, 500.00, 0.00, 320, 3200.00, 9, 101),
(9003, 1001, 'M0003', '王先生', '13900000003', 9101, 100.00, 0.00, 60, 600.00, 2, 102),
(9004, 1002, 'M1001', '赵先生', '13900000004', 9111, 300.00, 0.00, 150, 1500.00, 5, 201);

INSERT INTO mem_coupon_template (id, tenant_id, template_code, template_name, coupon_type, face_amount, threshold_amount, valid_days) VALUES
(9401, 1001, 'C20', '满100减20', 1, 20.00, 100.00, 30),
(9402, 1001, 'D10', '9折优惠券', 2, 0.00, 0.00, 30);

INSERT INTO mem_coupon (id, tenant_id, member_id, coupon_code, coupon_name, coupon_type, face_amount, threshold_amount, status, start_at, end_at) VALUES
(94011, 1001, 9001, 'CPN2026001', '满100减20', 1, 20.00, 100.00, 0, CURRENT_TIMESTAMP, TIMESTAMPADD(DAY, 30, CURRENT_TIMESTAMP)),
(94012, 1001, 9002, 'CPN2026002', '满100减20', 1, 20.00, 100.00, 0, CURRENT_TIMESTAMP, TIMESTAMPADD(DAY, 30, CURRENT_TIMESTAMP));

INSERT INTO mem_recharge_rule (id, tenant_id, rule_name, recharge_amount, gift_amount, gift_ratio) VALUES
(9501, 1001, '充1000送100', 1000.00, 100.00, 0.1000),
(9502, 1001, '充2000送300', 2000.00, 300.00, 0.1500);

INSERT INTO mem_setting (id, tenant_id, point_ratio, point_deduct_ratio, gift_balance_usable) VALUES
(9601, 1001, 1.0000, 0.5000, 1);

INSERT INTO mkt_promotion (id, tenant_id, store_id, promotion_code, promotion_name, promotion_type, discount_rate, start_at, end_at, status) VALUES
(17001, 1001, 101, 'P001', '工作日午市9折', 2, 0.9000, CURRENT_TIMESTAMP, TIMESTAMPADD(DAY, 30, CURRENT_TIMESTAMP), 1),
(17002, 1001, 101, 'P002', '会员充值送好礼', 4, 1.0000, CURRENT_TIMESTAMP, TIMESTAMPADD(DAY, 60, CURRENT_TIMESTAMP), 1),
(17003, 1002, 201, 'P101', '火锅菜品9折', 2, 0.9000, CURRENT_TIMESTAMP, TIMESTAMPADD(DAY, 30, CURRENT_TIMESTAMP), 1);

INSERT INTO trade_credit_corp (id, tenant_id, corp_code, corp_name, contact_name, contact_phone, credit_limit, balance) VALUES
(13001, 1001, 'CORP01', '锦程科技有限公司', '刘经理', '13700000001', 50000.00, 0.00),
(13002, 1001, 'CORP02', '海联商贸有限公司', '周经理', '13700000002', 30000.00, 0.00);

INSERT INTO inv_material_type (id, tenant_id, type_code, type_name, sort) VALUES
(9301, 1001, 'MEAT', '肉类', 1), (9302, 1001, 'VEG', '蔬菜', 2), (9303, 1001, 'SEASON', '调料', 3);

INSERT INTO inv_material (id, tenant_id, material_code, material_name, material_type_id, unit_id, cost_price, safety_qty) VALUES
(11001, 1001, 'M001', '鸡胸肉', 9301, 4004, 12.5000, 10),
(11002, 1001, 'M002', '花生米', 9303, 4004, 8.0000, 5),
(11003, 1001, 'M003', '黄瓜', 9302, 4004, 3.5000, 8),
(11004, 1001, 'M004', '五花肉', 9301, 4004, 18.0000, 10),
(11005, 1001, 'M005', '大米', 9303, 4004, 4.0000, 50),
(11006, 1001, 'M006', '木耳', 9302, 4004, 22.0000, 5),
(11007, 1002, 'M101', '毛肚', 9301, 4004, 38.0000, 10),
(11008, 1002, 'M102', '肥牛', 9301, 4004, 32.0000, 10);

INSERT INTO inv_warehouse (id, tenant_id, store_id, warehouse_code, warehouse_name, warehouse_type) VALUES
(9901, 1001, 101, 'WH01', '门店主仓', 1),
(9902, 1001, 101, 'WH02', '吧台仓', 2),
(9903, 1001, 102, 'WH01', '门店主仓', 1),
(9904, 1002, 201, 'WH01', '门店主仓', 1);

INSERT INTO inv_supplier (id, tenant_id, supplier_code, supplier_name, contact_name, contact_phone) VALUES
(9201, 1001, 'S001', '鲜达食材配送', '张经理', '13600000001'),
(9202, 1001, 'S002', '绿源蔬菜批发', '王经理', '13600000002');

INSERT INTO inv_stock (id, tenant_id, store_id, warehouse_id, material_id, qty, cost_price, amount) VALUES
(12001, 1001, 101, 9901, 11001, 25.000, 12.5000, 312.50),
(12002, 1001, 101, 9901, 11002, 8.000, 8.0000, 64.00),
(12003, 1001, 101, 9901, 11003, 6.000, 3.5000, 21.00),
(12004, 1001, 101, 9901, 11004, 15.000, 18.0000, 270.00),
(12005, 1001, 101, 9901, 11005, 80.000, 4.0000, 320.00),
(12006, 1001, 101, 9901, 11006, 4.000, 22.0000, 88.00),
(12007, 1001, 102, 9903, 11001, 12.000, 12.5000, 150.00),
(12008, 1002, 201, 9904, 11007, 4.000, 38.0000, 152.00),
(12009, 1002, 201, 9904, 11008, 9.000, 32.0000, 288.00);

INSERT INTO inv_dish_recipe (id, tenant_id, dish_id, material_id, qty) VALUES
(18001, 1001, 8001, 11001, 0.250), (18002, 1001, 8001, 11002, 0.050),
(18003, 1001, 8002, 11001, 0.200), (18004, 1001, 8003, 11003, 0.150),
(18005, 1001, 8004, 11004, 0.300), (18006, 1001, 8007, 11005, 0.200);

INSERT INTO trade_o2o_order (id, tenant_id, store_id, business_date, platform, platform_order_no, order_status, goods_amount, package_fee, delivery_fee, commission_amount, payable_amount, receiver_name, receiver_phone, receiver_address, expected_time) VALUES
(16001, 1001, 101, CURRENT_DATE, 'MEITUAN', 'MT20261213001', 0, 68.00, 3.00, 5.00, 4.10, 76.00, '张先生', '13500000001', '南京西路120号1号楼', TIMESTAMPADD(MINUTE, 40, CURRENT_TIMESTAMP)),
(16002, 1001, 101, CURRENT_DATE, 'ELEME', 'EL20261213002', 1, 45.00, 2.00, 4.00, 2.70, 51.00, '李女士', '13500000002', '黄陂北路50号', TIMESTAMPADD(MINUTE, 35, CURRENT_TIMESTAMP)),
(16003, 1001, 101, CURRENT_DATE, 'DOUYIN', 'DY20261213003', 2, 88.00, 3.00, 6.00, 5.30, 97.00, '王先生', '13500000003', '人民大道200号', TIMESTAMPADD(MINUTE, 30, CURRENT_TIMESTAMP)),
(16004, 1001, 102, CURRENT_DATE, 'MEITUAN', 'MT20261213004', 4, 52.00, 2.00, 5.00, 3.10, 59.00, '赵女士', '13500000004', '滨江大道220号', CURRENT_TIMESTAMP),
(16005, 1002, 201, CURRENT_DATE, 'ELEME', 'EL20261213005', 0, 66.00, 3.00, 4.00, 4.00, 73.00, '陈先生', '13500000005', '春熙路8号', TIMESTAMPADD(MINUTE, 45, CURRENT_TIMESTAMP));

INSERT INTO trade_groupon_voucher (id, tenant_id, store_id, business_date, platform, voucher_code, voucher_name, face_amount, verify_amount, status, verify_at, verify_by) VALUES
(16101, 1001, 101, CURRENT_DATE, 'MEITUAN', 'MTG2026001', '双人套餐团购券', 128.00, 128.00, 1, CURRENT_TIMESTAMP, 112),
(16102, 1001, 101, CURRENT_DATE, 'DOUYIN', 'DYG2026002', '四人火锅套餐券', 268.00, 268.00, 1, CURRENT_TIMESTAMP, 112),
(16103, 1001, 101, CURRENT_DATE, 'MEITUAN', 'MTG2026003', '单品代金券', 50.00, 0.00, 0, NULL, 0);

INSERT INTO dev_printer (id, tenant_id, store_id, printer_name, printer_type, ip, port) VALUES
(19001, 1001, 101, '前台小票机', 1, '192.168.1.50', 9100),
(19002, 1001, 101, '后厨打印机', 2, '192.168.1.51', 9100);

INSERT INTO dev_device (id, tenant_id, store_id, device_name, device_type, device_sn, status, last_online_at) VALUES
(19011, 1001, 101, '收银一体机01', 'POS', 'POS-SN-001', 1, CURRENT_TIMESTAMP),
(19012, 1001, 101, 'KDS 显示屏', 'KDS', 'KDS-SN-001', 0, CURRENT_TIMESTAMP);

INSERT INTO dev_kds_config (id, tenant_id, store_id, kds_name, kitchen_types) VALUES
(19021, 1001, 101, '热菜档口', '热菜,主食'),
(19022, 1001, 101, '凉菜档口', '凉菜');

INSERT INTO pay_channel (id, tenant_id, channel_code, channel_name, pay_type) VALUES
(19501, 1001, 'WXPAY', '微信支付渠道', 2),
(19502, 1001, 'ALIPAY', '支付宝渠道', 3);

INSERT INTO sys_config (id, tenant_id, store_id, config_key, config_value, remark) VALUES
(19601, 1001, 0, 'scan_order', '1', '扫码点餐开关'),
(19602, 1001, 101, 'o2o_store_bind', 'MEITUAN:SHOP001', '外卖门店绑定'),
(19603, 1001, 0, 'service_charge', '0', '服务费比例');

INSERT INTO sys_dict_type (id, tenant_id, dict_code, dict_name) VALUES
(19701, 0, 'order_status', '订单状态'), (19702, 0, 'pay_type', '支付方式');

INSERT INTO sys_dict_item (id, tenant_id, dict_code, item_label, item_value, sort) VALUES
(19711, 0, 'order_status', '待下单', '0', 1), (19712, 0, 'order_status', '已下单', '1', 2),
(19713, 0, 'order_status', '制作中', '2', 3), (19714, 0, 'order_status', '待结账', '3', 4),
(19715, 0, 'order_status', '已结账', '4', 5), (19716, 0, 'order_status', '已挂账', '5', 6);

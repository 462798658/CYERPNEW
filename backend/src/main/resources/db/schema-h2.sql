CREATE TABLE IF NOT EXISTS sys_tenant (
  id BIGINT PRIMARY KEY,
  tenant_code VARCHAR(32) NOT NULL,
  tenant_name VARCHAR(100) NOT NULL,
  short_name VARCHAR(50) DEFAULT '',
  industry_type TINYINT DEFAULT 1,
  contact_name VARCHAR(50) DEFAULT '',
  contact_phone VARCHAR(64) DEFAULT '',
  status TINYINT DEFAULT 1,
  isolation_mode TINYINT DEFAULT 1,
  max_store INT DEFAULT 5,
  max_user INT DEFAULT 50,
  expire_at TIMESTAMP NULL,
  remark VARCHAR(500) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_tenant_plan (
  id BIGINT PRIMARY KEY,
  plan_code VARCHAR(32) NOT NULL,
  plan_name VARCHAR(64) NOT NULL,
  price DECIMAL(12,2) DEFAULT 0,
  billing_cycle TINYINT DEFAULT 1,
  max_store INT DEFAULT 5,
  max_user INT DEFAULT 50,
  max_dish INT DEFAULT 1000,
  status TINYINT DEFAULT 1,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_region (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  parent_id BIGINT DEFAULT 0,
  region_code VARCHAR(32) NOT NULL,
  region_name VARCHAR(64) NOT NULL,
  region_level TINYINT DEFAULT 1,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_store (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  region_id BIGINT DEFAULT 0,
  store_code VARCHAR(32) NOT NULL,
  store_name VARCHAR(100) NOT NULL,
  store_type TINYINT DEFAULT 1,
  business_mode TINYINT DEFAULT 1,
  service_mode TINYINT DEFAULT 1,
  status TINYINT DEFAULT 1,
  province VARCHAR(32) DEFAULT '',
  city VARCHAR(32) DEFAULT '',
  district VARCHAR(32) DEFAULT '',
  address VARCHAR(255) DEFAULT '',
  phone VARCHAR(32) DEFAULT '',
  manager_user_id BIGINT DEFAULT 0,
  business_hours VARCHAR(64) DEFAULT '10:00-22:00',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_user (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  employee_no VARCHAR(32) DEFAULT '',
  username VARCHAR(64) NOT NULL,
  password_hash VARCHAR(120) NOT NULL,
  real_name VARCHAR(64) NOT NULL,
  phone VARCHAR(64) DEFAULT '',
  position VARCHAR(64) DEFAULT '',
  is_platform_admin TINYINT DEFAULT 0,
  status TINYINT DEFAULT 1,
  last_login_at TIMESTAMP NULL,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_role (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  role_code VARCHAR(64) NOT NULL,
  role_name VARCHAR(64) NOT NULL,
  role_type TINYINT DEFAULT 3,
  data_scope TINYINT DEFAULT 5,
  is_system TINYINT DEFAULT 0,
  status TINYINT DEFAULT 1,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_menu (
  id BIGINT PRIMARY KEY,
  parent_id BIGINT DEFAULT 0,
  menu_name VARCHAR(64) NOT NULL,
  menu_type TINYINT DEFAULT 1,
  permission_code VARCHAR(96) DEFAULT '',
  route_path VARCHAR(128) DEFAULT '',
  component VARCHAR(128) DEFAULT '',
  icon VARCHAR(32) DEFAULT '',
  sort INT DEFAULT 0,
  client_type TINYINT DEFAULT 1,
  platform_only TINYINT DEFAULT 0,
  visible TINYINT DEFAULT 1,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_user_role (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  scope_type TINYINT DEFAULT 1,
  scope_id BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_user_store (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  is_default TINYINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_role_menu (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  menu_id BIGINT NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_config (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  config_key VARCHAR(64) NOT NULL,
  config_value VARCHAR(500) DEFAULT '',
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_oper_log (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  user_id BIGINT DEFAULT 0,
  user_name VARCHAR(64) DEFAULT '',
  module VARCHAR(64) DEFAULT '',
  action VARCHAR(64) DEFAULT '',
  request_uri VARCHAR(255) DEFAULT '',
  http_method VARCHAR(16) DEFAULT '',
  result_code INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_login_log (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT DEFAULT 0,
  user_id BIGINT DEFAULT 0,
  username VARCHAR(64) DEFAULT '',
  success TINYINT DEFAULT 1,
  fail_reason VARCHAR(255) DEFAULT '',
  ip VARCHAR(64) DEFAULT '',
  device_info VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_dict_type (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT DEFAULT 0,
  dict_code VARCHAR(64) NOT NULL,
  dict_name VARCHAR(64) NOT NULL,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_dict_item (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT DEFAULT 0,
  dict_code VARCHAR(64) NOT NULL,
  item_label VARCHAR(64) NOT NULL,
  item_value VARCHAR(64) NOT NULL,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_common_remark (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  remark_type VARCHAR(32) DEFAULT '',
  content VARCHAR(255) NOT NULL,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS biz_area (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  area_code VARCHAR(32) NOT NULL,
  area_name VARCHAR(64) NOT NULL,
  area_type TINYINT DEFAULT 1,
  min_charge DECIMAL(12,2) DEFAULT 0,
  service_charge_rate DECIMAL(6,4) DEFAULT 0,
  category_ids VARCHAR(2000) DEFAULT '',
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_biz_area_store ON biz_area (store_id, status, sort);

CREATE TABLE IF NOT EXISTS biz_table_type (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  type_name VARCHAR(32) NOT NULL,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_biz_table_type_tenant ON biz_table_type (tenant_id, status, sort);

CREATE TABLE IF NOT EXISTS biz_table (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  area_id BIGINT DEFAULT 0,
  table_code VARCHAR(32) NOT NULL,
  table_name VARCHAR(64) NOT NULL,
  seat_count INT DEFAULT 4,
  table_type TINYINT DEFAULT 1,
  table_type_id BIGINT DEFAULT 0,
  attach_fee_id BIGINT DEFAULT 0,
  accept_reserve TINYINT DEFAULT 1,
  scan_order_mode VARCHAR(32) DEFAULT 'default',
  overtime_start_minutes INT DEFAULT 0,
  overtime_ahead_minutes INT DEFAULT 0,
  remind_times INT DEFAULT 0,
  remind_interval_minutes INT DEFAULT 5,
  min_charge DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  sort INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_biz_table_store ON biz_table (store_id, area_id, status, sort);

CREATE TABLE IF NOT EXISTS biz_table_session (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  table_id BIGINT NOT NULL,
  session_no VARCHAR(40) NOT NULL,
  business_date DATE NOT NULL,
  guest_count INT DEFAULT 1,
  member_id BIGINT DEFAULT 0,
  order_count INT DEFAULT 0,
  order_id BIGINT DEFAULT 0,
  total_amount DECIMAL(12,2) DEFAULT 0,
  paid_amount DECIMAL(12,2) DEFAULT 0,
  deposit_amount DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  open_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  open_by BIGINT DEFAULT 0,
  close_at TIMESTAMP NULL,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS biz_pay_method (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  method_code VARCHAR(32) NOT NULL,
  method_name VARCHAR(64) NOT NULL,
  pay_type TINYINT DEFAULT 1,
  status TINYINT DEFAULT 1,
  sort INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS biz_surcharge (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  surcharge_name VARCHAR(64) NOT NULL,
  surcharge_type TINYINT DEFAULT 1,
  rate DECIMAL(6,4) DEFAULT 0,
  amount DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS prod_unit (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  unit_code VARCHAR(32) NOT NULL,
  unit_name VARCHAR(20) NOT NULL,
  sort_no INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_prod_unit_store ON prod_unit (tenant_id, store_id, status, sort_no);
CREATE INDEX IF NOT EXISTS idx_prod_unit_name ON prod_unit (tenant_id, store_id, unit_name);

CREATE TABLE IF NOT EXISTS prod_category (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  category_code VARCHAR(32) NOT NULL,
  category_name VARCHAR(64) NOT NULL,
  category_type TINYINT DEFAULT 1,
  parent_id BIGINT DEFAULT 0,
  category_level TINYINT DEFAULT 1,
  category_path VARCHAR(200) DEFAULT '',
  source TINYINT DEFAULT 1,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_prod_category_tenant ON prod_category (tenant_id, parent_id, status, sort);

CREATE TABLE IF NOT EXISTS prod_dish (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  category_id BIGINT DEFAULT 0,
  dish_code VARCHAR(32) NOT NULL,
  dish_name VARCHAR(100) NOT NULL,
  pinyin_code VARCHAR(20) DEFAULT '',
  dish_type TINYINT DEFAULT 1,
  sale_price DECIMAL(12,2) DEFAULT 0,
  member_price DECIMAL(12,2) DEFAULT 0,
  member_price2 DECIMAL(12,2) DEFAULT 0,
  member_price3 DECIMAL(12,2) DEFAULT 0,
  cost_price DECIMAL(12,4) DEFAULT 0,
  unit_id BIGINT DEFAULT 0,
  unit_name VARCHAR(32) DEFAULT '',
  barcode VARCHAR(32) DEFAULT '',
  description VARCHAR(50) DEFAULT '',
  min_qty DECIMAL(10,2) DEFAULT 1,
  step_qty DECIMAL(10,2) DEFAULT 1,
  order_limit_qty INT DEFAULT 0,
  commission_type TINYINT DEFAULT 0,
  commission_value DECIMAL(12,2) DEFAULT 0,
  plan_id BIGINT DEFAULT 0,
  pack_fee_type TINYINT DEFAULT 1,
  finance_category VARCHAR(64) DEFAULT '',
  image_url VARCHAR(255) DEFAULT '',
  banner_image_url VARCHAR(255) DEFAULT '',
  channel_pos TINYINT DEFAULT 1,
  channel_scan TINYINT DEFAULT 1,
  channel_pad TINYINT DEFAULT 1,
  channel_staff TINYINT DEFAULT 1,
  attr_discountable TINYINT DEFAULT 1,
  attr_kitchen_print TINYINT DEFAULT 1,
  attr_label_print TINYINT DEFAULT 1,
  attr_points TINYINT DEFAULT 1,
  attr_min_charge TINYINT DEFAULT 1,
  attr_giftable TINYINT DEFAULT 1,
  attr_market_price TINYINT DEFAULT 0,
  attr_stock TINYINT DEFAULT 1,
  attr_scan_dine_in TINYINT DEFAULT 0,
  attr_recommend TINYINT DEFAULT 0,
  attr_weigh TINYINT DEFAULT 0,
  attr_direct_sale TINYINT DEFAULT 0,
  attr_service_fee TINYINT DEFAULT 0,
  attr_multi_eat TINYINT DEFAULT 0,
  attr_gift_pay TINYINT DEFAULT 1,
  sale_date_type TINYINT DEFAULT 0,
  sale_start TIMESTAMP NULL,
  sale_end TIMESTAMP NULL,
  hq_locked TINYINT DEFAULT 0,
  kitchen_type VARCHAR(32) DEFAULT '',
  sold_out TINYINT DEFAULT 0,
  status TINYINT DEFAULT 1,
  sort INT DEFAULT 0,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_prod_dish_store ON prod_dish (tenant_id, store_id, category_id, status, sort);
CREATE INDEX IF NOT EXISTS idx_prod_dish_code ON prod_dish (tenant_id, store_id, dish_code);

CREATE TABLE IF NOT EXISTS dish_badge (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  badge_name VARCHAR(4) NOT NULL,
  display_type TINYINT DEFAULT 1,
  image_url VARCHAR(255) DEFAULT '',
  source_type TINYINT DEFAULT 2,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_dish_badge_store ON dish_badge (tenant_id, store_id, status);
CREATE INDEX IF NOT EXISTS idx_dish_badge_name ON dish_badge (tenant_id, store_id, badge_name);

CREATE TABLE IF NOT EXISTS dish_badge_relation (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  badge_id BIGINT NOT NULL,
  dish_id BIGINT NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_badge_dish UNIQUE (badge_id, dish_id)
);

CREATE INDEX IF NOT EXISTS idx_badge_relation_badge ON dish_badge_relation (badge_id);
CREATE INDEX IF NOT EXISTS idx_badge_relation_dish ON dish_badge_relation (dish_id);

CREATE TABLE IF NOT EXISTS biz_output_station (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  station_code VARCHAR(32) DEFAULT '',
  station_name VARCHAR(32) NOT NULL,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_output_station ON biz_output_station (tenant_id, store_id, status);

CREATE TABLE IF NOT EXISTS eat_way_group (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  group_name VARCHAR(20) NOT NULL,
  sort_no INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_eat_way_group ON eat_way_group (tenant_id, store_id, status, sort_no);

CREATE TABLE IF NOT EXISTS eat_way (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  group_id BIGINT NOT NULL,
  eat_way_name VARCHAR(20) NOT NULL,
  add_type VARCHAR(20) DEFAULT 'none',
  add_amount DECIMAL(10,2) DEFAULT 0,
  output_station_id BIGINT DEFAULT 0,
  sort_no INT DEFAULT 0,
  global_sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_eat_way_group_sort ON eat_way (tenant_id, group_id, status, sort_no);
CREATE INDEX IF NOT EXISTS idx_eat_way_global ON eat_way (tenant_id, store_id, status, global_sort);
CREATE INDEX IF NOT EXISTS idx_eat_way_name ON eat_way (tenant_id, group_id, eat_way_name);

CREATE TABLE IF NOT EXISTS must_order_plan (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  plan_name VARCHAR(50) NOT NULL,
  channels VARCHAR(255) DEFAULT '',
  time_type TINYINT DEFAULT 1,
  start_at TIMESTAMP NULL,
  end_at TIMESTAMP NULL,
  all_area TINYINT DEFAULT 1,
  area_ids VARCHAR(255) DEFAULT '',
  order_type TINYINT DEFAULT 1,
  rule_type TINYINT DEFAULT 1,
  check_order TINYINT DEFAULT 1,
  check_settle TINYINT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_must_order_plan ON must_order_plan (tenant_id, store_id, status, start_at, end_at);
CREATE INDEX IF NOT EXISTS idx_must_order_plan_name ON must_order_plan (tenant_id, store_id, plan_name);

CREATE TABLE IF NOT EXISTS must_order_plan_dish (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  plan_id BIGINT NOT NULL,
  dish_id BIGINT NOT NULL,
  dish_name VARCHAR(100) NOT NULL,
  unit_name VARCHAR(20) DEFAULT '',
  spec_summary VARCHAR(120) DEFAULT '',
  qty DECIMAL(10,2) DEFAULT 1,
  sort_no INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_must_order_plan_dish ON must_order_plan_dish (tenant_id, plan_id);

CREATE TABLE IF NOT EXISTS prod_spec_dict (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  spec_name VARCHAR(20) NOT NULL,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_prod_spec_dict ON prod_spec_dict (tenant_id, store_id, status, sort);
CREATE INDEX IF NOT EXISTS idx_prod_spec_dict_name ON prod_spec_dict (tenant_id, store_id, spec_name);

CREATE TABLE IF NOT EXISTS prod_practice_group (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  group_name VARCHAR(20) NOT NULL,
  allow_modify_qty TINYINT DEFAULT 0,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_prod_practice_group ON prod_practice_group (tenant_id, store_id, status, sort);

CREATE TABLE IF NOT EXISTS prod_practice (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  group_id BIGINT DEFAULT 0,
  practice_category VARCHAR(32) DEFAULT '',
  practice_name VARCHAR(32) NOT NULL,
  add_type TINYINT DEFAULT 0,
  add_amount DECIMAL(12,2) DEFAULT 0,
  pos_code VARCHAR(32) DEFAULT '',
  group_sort INT DEFAULT 0,
  global_sort INT DEFAULT 0,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_prod_practice ON prod_practice (tenant_id, status, sort);
CREATE INDEX IF NOT EXISTS idx_prod_practice_group_sort ON prod_practice (tenant_id, group_id, status, group_sort);
CREATE INDEX IF NOT EXISTS idx_prod_practice_pos ON prod_practice (tenant_id, pos_code);

CREATE TABLE IF NOT EXISTS prod_dish_practice_group (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  dish_id BIGINT NOT NULL,
  group_name VARCHAR(32) NOT NULL,
  required_flag TINYINT DEFAULT 0,
  max_select INT DEFAULT 0,
  sort INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dish_practice_group ON prod_dish_practice_group (tenant_id, dish_id, sort);

CREATE TABLE IF NOT EXISTS prod_dish_practice_item (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  group_id BIGINT NOT NULL,
  practice_id BIGINT DEFAULT 0,
  practice_name VARCHAR(32) NOT NULL,
  add_type TINYINT DEFAULT 0,
  add_amount DECIMAL(12,2) DEFAULT 0,
  is_default TINYINT DEFAULT 0,
  sort INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dish_practice_item ON prod_dish_practice_item (tenant_id, group_id, sort);

CREATE TABLE IF NOT EXISTS prod_dish_spec (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  dish_id BIGINT NOT NULL,
  spec_id BIGINT DEFAULT 0,
  spec_name VARCHAR(32) NOT NULL,
  default_qty DECIMAL(10,2) DEFAULT 1,
  price DECIMAL(12,2) DEFAULT 0,
  member_price1 DECIMAL(12,2) DEFAULT 0,
  member_price2 DECIMAL(12,2) DEFAULT 0,
  member_price3 DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  sort INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dish_spec ON prod_dish_spec (tenant_id, dish_id, sort);

CREATE TABLE IF NOT EXISTS prod_store_dish (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  dish_id BIGINT NOT NULL,
  sale_price DECIMAL(12,2) DEFAULT 0,
  member_price DECIMAL(12,2) DEFAULT 0,
  member_price2 DECIMAL(12,2) DEFAULT 0,
  member_price3 DECIMAL(12,2) DEFAULT 0,
  sale_status TINYINT DEFAULT 1,
  sold_out TINYINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS prod_combo (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  combo_name VARCHAR(30) NOT NULL,
  category_id BIGINT DEFAULT 0,
  combo_type TINYINT DEFAULT 2,
  price DECIMAL(10,2) DEFAULT 0,
  member_price1 DECIMAL(10,2) DEFAULT 0,
  member_price2 DECIMAL(10,2) DEFAULT 0,
  member_price3 DECIMAL(10,2) DEFAULT 0,
  unit VARCHAR(10) DEFAULT '',
  channel VARCHAR(20) DEFAULT 'offline',
  pos_code VARCHAR(32) DEFAULT '',
  pinyin_code VARCHAR(64) DEFAULT '',
  commission_type TINYINT DEFAULT 0,
  commission_value DECIMAL(10,2) DEFAULT 0,
  cost_price DECIMAL(10,2) DEFAULT 0,
  order_limit INT DEFAULT 0,
  sale_weekdays CHAR(7) DEFAULT '1111111',
  sale_time_slots VARCHAR(500) DEFAULT '[{"start":"00:00","end":"23:59"}]',
  display_channels VARCHAR(50) DEFAULT 'pos,scan,pad,staff',
  image_url VARCHAR(255) DEFAULT '',
  banner_url VARCHAR(255) DEFAULT '',
  attr_discount TINYINT DEFAULT 1,
  attr_min_consume TINYINT DEFAULT 1,
  attr_point TINYINT DEFAULT 1,
  attr_gift TINYINT DEFAULT 1,
  attr_recommend TINYINT DEFAULT 0,
  attr_gift_balance TINYINT DEFAULT 1,
  status TINYINT DEFAULT 1,
  hq_locked TINYINT DEFAULT 0,
  start_time TIMESTAMP NULL,
  end_time TIMESTAMP NULL,
  sort INT DEFAULT 0,
  remark VARCHAR(255) DEFAULT '',
  created_by BIGINT DEFAULT 0,
  updated_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_prod_combo_store ON prod_combo (tenant_id, store_id, status, deleted_flag);
CREATE INDEX IF NOT EXISTS idx_prod_combo_name ON prod_combo (tenant_id, combo_name);

CREATE TABLE IF NOT EXISTS combo_group (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  combo_id BIGINT NOT NULL,
  group_name VARCHAR(30) NOT NULL,
  select_count INT DEFAULT 1,
  repeat_allowed TINYINT DEFAULT 0,
  select_mode VARCHAR(16) DEFAULT 'qty',
  sort INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_combo_group ON combo_group (tenant_id, combo_id, sort);

CREATE TABLE IF NOT EXISTS combo_item (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  combo_id BIGINT NOT NULL,
  group_id BIGINT NOT NULL,
  dish_id BIGINT NOT NULL,
  spec_id BIGINT DEFAULT 0,
  spec_name VARCHAR(32) DEFAULT '',
  quantity DECIMAL(10,2) DEFAULT 1,
  unit VARCHAR(10) DEFAULT '',
  price DECIMAL(10,2) DEFAULT 0,
  add_price DECIMAL(10,2) DEFAULT 0,
  reduce_price DECIMAL(10,2) DEFAULT 0,
  is_required TINYINT DEFAULT 0,
  sort INT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_combo_item ON combo_item (tenant_id, combo_id, group_id, sort);

CREATE TABLE IF NOT EXISTS prod_tag (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  tag_name VARCHAR(32) NOT NULL,
  tag_color VARCHAR(16) DEFAULT '',
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS trade_order (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  business_date DATE NOT NULL,
  order_no VARCHAR(40) NOT NULL,
  order_type TINYINT DEFAULT 1,
  channel TINYINT DEFAULT 1,
  table_session_id BIGINT DEFAULT 0,
  table_id BIGINT DEFAULT 0,
  table_name VARCHAR(64) DEFAULT '',
  queue_no VARCHAR(16) DEFAULT '',
  member_id BIGINT DEFAULT 0,
  member_card_no VARCHAR(32) DEFAULT '',
  guest_count INT DEFAULT 1,
  status TINYINT DEFAULT 1,
  original_amount DECIMAL(12,2) DEFAULT 0,
  payable_amount DECIMAL(12,2) DEFAULT 0,
  paid_amount DECIMAL(12,2) DEFAULT 0,
  credit_amount DECIMAL(12,2) DEFAULT 0,
  discount_amount DECIMAL(12,2) DEFAULT 0,
  refund_amount DECIMAL(12,2) DEFAULT 0,
  cost_amount DECIMAL(12,2) DEFAULT 0,
  gross_profit DECIMAL(12,2) DEFAULT 0,
  coupon_discount_amount DECIMAL(12,2) DEFAULT 0,
  round_off DECIMAL(12,2) DEFAULT 0,
  remark VARCHAR(255) DEFAULT '',
  cashier_id BIGINT DEFAULT 0,
  shift_id BIGINT DEFAULT 0,
  cancel_reason VARCHAR(255) DEFAULT '',
  checkout_at TIMESTAMP NULL,
  created_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trade_order_item (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  order_id BIGINT NOT NULL,
  dish_id BIGINT NOT NULL,
  combo_id BIGINT DEFAULT 0,
  dish_name VARCHAR(100) DEFAULT '',
  category_id BIGINT DEFAULT 0,
  unit_price DECIMAL(12,2) DEFAULT 0,
  qty DECIMAL(12,3) DEFAULT 1,
  amount DECIMAL(12,2) DEFAULT 0,
  discount_amount DECIMAL(12,2) DEFAULT 0,
  net_amount DECIMAL(12,2) DEFAULT 0,
  cost_price DECIMAL(12,4) DEFAULT 0,
  cost_amount DECIMAL(12,2) DEFAULT 0,
  flavor_text VARCHAR(255) DEFAULT '',
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trade_payment (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  business_date DATE NOT NULL,
  order_id BIGINT NOT NULL,
  pay_no VARCHAR(40) NOT NULL,
  pay_type TINYINT DEFAULT 1,
  method_code VARCHAR(32) DEFAULT '',
  amount DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  channel_trade_no VARCHAR(64) DEFAULT '',
  paid_at TIMESTAMP NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trade_refund (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  business_date DATE NOT NULL,
  order_id BIGINT NOT NULL,
  refund_no VARCHAR(40) NOT NULL,
  amount DECIMAL(12,2) DEFAULT 0,
  reason VARCHAR(255) DEFAULT '',
  refund_type TINYINT DEFAULT 1,
  status TINYINT DEFAULT 1,
  created_by BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trade_sensitive_log (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  business_date DATE NOT NULL,
  order_id BIGINT DEFAULT 0,
  oper_type TINYINT DEFAULT 1,
  amount DECIMAL(12,2) DEFAULT 0,
  reason VARCHAR(255) DEFAULT '',
  user_id BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trade_shift (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  shift_no VARCHAR(40) NOT NULL,
  shift_name VARCHAR(32) DEFAULT '早班',
  business_date DATE NOT NULL,
  cashier_id BIGINT DEFAULT 0,
  start_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  end_at TIMESTAMP NULL,
  status TINYINT DEFAULT 0,
  order_count INT DEFAULT 0,
  order_amount DECIMAL(12,2) DEFAULT 0,
  paid_amount DECIMAL(12,2) DEFAULT 0,
  refund_amount DECIMAL(12,2) DEFAULT 0,
  credit_amount DECIMAL(12,2) DEFAULT 0,
  cash_should DECIMAL(12,2) DEFAULT 0,
  cash_actual DECIMAL(12,2) DEFAULT 0,
  cash_diff DECIMAL(12,2) DEFAULT 0,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trade_credit_corp (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  corp_code VARCHAR(32) NOT NULL,
  corp_name VARCHAR(100) NOT NULL,
  contact_name VARCHAR(50) DEFAULT '',
  contact_phone VARCHAR(32) DEFAULT '',
  credit_limit DECIMAL(12,2) DEFAULT 0,
  balance DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS trade_credit_bill (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  business_date DATE NOT NULL,
  bill_no VARCHAR(40) NOT NULL,
  corp_id BIGINT NOT NULL,
  order_id BIGINT DEFAULT 0,
  amount DECIMAL(12,2) DEFAULT 0,
  settled_amount DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  signer_name VARCHAR(64) DEFAULT '',
  bill_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  settled_at TIMESTAMP NULL,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trade_o2o_order (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  business_date DATE NOT NULL,
  platform VARCHAR(32) DEFAULT 'MEITUAN',
  platform_order_no VARCHAR(64) NOT NULL,
  order_status TINYINT DEFAULT 0,
  order_type TINYINT DEFAULT 1,
  goods_amount DECIMAL(12,2) DEFAULT 0,
  package_fee DECIMAL(12,2) DEFAULT 0,
  delivery_fee DECIMAL(12,2) DEFAULT 0,
  platform_discount DECIMAL(12,2) DEFAULT 0,
  merchant_discount DECIMAL(12,2) DEFAULT 0,
  commission_amount DECIMAL(12,2) DEFAULT 0,
  payable_amount DECIMAL(12,2) DEFAULT 0,
  settle_amount DECIMAL(12,2) DEFAULT 0,
  receiver_name VARCHAR(64) DEFAULT '',
  receiver_phone VARCHAR(32) DEFAULT '',
  receiver_address VARCHAR(255) DEFAULT '',
  expected_time TIMESTAMP NULL,
  accept_at TIMESTAMP NULL,
  finish_at TIMESTAMP NULL,
  cancel_reason VARCHAR(255) DEFAULT '',
  reconcile_status TINYINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trade_groupon_voucher (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  business_date DATE NOT NULL,
  platform VARCHAR(32) DEFAULT 'MEITUAN',
  voucher_code VARCHAR(64) NOT NULL,
  voucher_name VARCHAR(100) DEFAULT '',
  face_amount DECIMAL(12,2) DEFAULT 0,
  verify_amount DECIMAL(12,2) DEFAULT 0,
  order_id BIGINT DEFAULT 0,
  status TINYINT DEFAULT 0,
  verify_at TIMESTAMP NULL,
  verify_by BIGINT DEFAULT 0,
  reverse_at TIMESTAMP NULL,
  reverse_reason VARCHAR(255) DEFAULT '',
  settle_amount DECIMAL(12,2) DEFAULT 0,
  reconcile_status TINYINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS mem_type (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  type_code VARCHAR(32) NOT NULL,
  type_name VARCHAR(64) NOT NULL,
  discount_rate DECIMAL(6,4) DEFAULT 1,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS mem_member (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  card_no VARCHAR(32) NOT NULL,
  member_name VARCHAR(64) NOT NULL,
  phone VARCHAR(32) DEFAULT '',
  level_id BIGINT DEFAULT 0,
  balance DECIMAL(12,2) DEFAULT 0,
  gift_balance DECIMAL(12,2) DEFAULT 0,
  points BIGINT DEFAULT 0,
  total_consume DECIMAL(12,2) DEFAULT 0,
  visit_count INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  register_store_id BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS mem_wallet_txn (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  member_id BIGINT NOT NULL,
  txn_no VARCHAR(40) NOT NULL,
  txn_type TINYINT DEFAULT 1,
  amount DECIMAL(12,2) DEFAULT 0,
  gift_amount DECIMAL(12,2) DEFAULT 0,
  balance_after DECIMAL(12,2) DEFAULT 0,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS mem_point_txn (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  member_id BIGINT NOT NULL,
  txn_no VARCHAR(40) NOT NULL,
  txn_type TINYINT DEFAULT 1,
  points BIGINT DEFAULT 0,
  points_after BIGINT DEFAULT 0,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS mem_coupon_template (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  template_code VARCHAR(32) NOT NULL,
  template_name VARCHAR(64) NOT NULL,
  coupon_type TINYINT DEFAULT 1,
  face_amount DECIMAL(12,2) DEFAULT 0,
  threshold_amount DECIMAL(12,2) DEFAULT 0,
  valid_days INT DEFAULT 30,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS mem_coupon (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  member_id BIGINT DEFAULT 0,
  coupon_code VARCHAR(32) NOT NULL,
  coupon_name VARCHAR(64) DEFAULT '',
  coupon_type TINYINT DEFAULT 1,
  face_amount DECIMAL(12,2) DEFAULT 0,
  threshold_amount DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 0,
  start_at TIMESTAMP NULL,
  end_at TIMESTAMP NULL,
  used_at TIMESTAMP NULL,
  used_store_id BIGINT DEFAULT 0,
  order_id BIGINT DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS mem_recharge_rule (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  rule_name VARCHAR(64) NOT NULL,
  recharge_amount DECIMAL(12,2) DEFAULT 0,
  gift_amount DECIMAL(12,2) DEFAULT 0,
  gift_ratio DECIMAL(6,4) DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS mem_setting (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  point_ratio DECIMAL(6,4) DEFAULT 0,
  point_deduct_ratio DECIMAL(6,4) DEFAULT 0,
  gift_balance_usable TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS mkt_promotion (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT DEFAULT 0,
  promotion_code VARCHAR(32) NOT NULL,
  promotion_name VARCHAR(100) NOT NULL,
  promotion_type TINYINT DEFAULT 1,
  discount_rate DECIMAL(6,4) DEFAULT 1,
  start_at TIMESTAMP NULL,
  end_at TIMESTAMP NULL,
  status TINYINT DEFAULT 1,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS inv_material_type (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  type_code VARCHAR(32) NOT NULL,
  type_name VARCHAR(64) NOT NULL,
  sort INT DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS inv_material (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  material_code VARCHAR(32) NOT NULL,
  material_name VARCHAR(100) NOT NULL,
  material_type_id BIGINT DEFAULT 0,
  unit_id BIGINT DEFAULT 0,
  cost_price DECIMAL(12,4) DEFAULT 0,
  safety_qty DECIMAL(12,3) DEFAULT 0,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS inv_warehouse (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  warehouse_code VARCHAR(32) NOT NULL,
  warehouse_name VARCHAR(64) NOT NULL,
  warehouse_type TINYINT DEFAULT 1,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS inv_supplier (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  supplier_code VARCHAR(32) NOT NULL,
  supplier_name VARCHAR(100) NOT NULL,
  contact_name VARCHAR(50) DEFAULT '',
  contact_phone VARCHAR(32) DEFAULT '',
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS inv_bill (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  bill_no VARCHAR(40) NOT NULL,
  bill_type TINYINT DEFAULT 2,
  warehouse_id BIGINT DEFAULT 0,
  target_warehouse_id BIGINT DEFAULT 0,
  supplier_id BIGINT DEFAULT 0,
  business_date DATE NOT NULL,
  total_qty DECIMAL(12,3) DEFAULT 0,
  total_amount DECIMAL(12,2) DEFAULT 0,
  diff_amount DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  apply_user_id BIGINT DEFAULT 0,
  audit_user_id BIGINT DEFAULT 0,
  audit_at TIMESTAMP NULL,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS inv_bill_item (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  bill_id BIGINT NOT NULL,
  material_id BIGINT NOT NULL,
  material_name VARCHAR(100) DEFAULT '',
  unit_id BIGINT DEFAULT 0,
  book_qty DECIMAL(12,3) DEFAULT 0,
  actual_qty DECIMAL(12,3) DEFAULT 0,
  qty DECIMAL(12,3) DEFAULT 0,
  diff_qty DECIMAL(12,3) DEFAULT 0,
  cost_price DECIMAL(12,4) DEFAULT 0,
  amount DECIMAL(12,2) DEFAULT 0,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS inv_stock (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  warehouse_id BIGINT NOT NULL,
  material_id BIGINT NOT NULL,
  qty DECIMAL(12,3) DEFAULT 0,
  cost_price DECIMAL(12,4) DEFAULT 0,
  amount DECIMAL(12,2) DEFAULT 0,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS inv_stock_txn (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  warehouse_id BIGINT NOT NULL,
  material_id BIGINT NOT NULL,
  txn_type TINYINT DEFAULT 1,
  direction TINYINT DEFAULT 1,
  qty DECIMAL(12,3) DEFAULT 0,
  qty_after DECIMAL(12,3) DEFAULT 0,
  cost_price DECIMAL(12,4) DEFAULT 0,
  biz_no VARCHAR(40) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS inv_dish_recipe (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  dish_id BIGINT NOT NULL,
  material_id BIGINT NOT NULL,
  qty DECIMAL(12,3) DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS fin_day_close (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  business_date DATE NOT NULL,
  close_no VARCHAR(40) NOT NULL,
  order_count INT DEFAULT 0,
  paid_amount DECIMAL(12,2) DEFAULT 0,
  credit_amount DECIMAL(12,2) DEFAULT 0,
  refund_amount DECIMAL(12,2) DEFAULT 0,
  cash_amount DECIMAL(12,2) DEFAULT 0,
  online_amount DECIMAL(12,2) DEFAULT 0,
  discount_amount DECIMAL(12,2) DEFAULT 0,
  cost_amount DECIMAL(12,2) DEFAULT 0,
  gross_profit DECIMAL(12,2) DEFAULT 0,
  status TINYINT DEFAULT 1,
  generate_by BIGINT DEFAULT 0,
  generate_at TIMESTAMP NULL,
  check_by BIGINT DEFAULT 0,
  check_at TIMESTAMP NULL,
  lock_at TIMESTAMP NULL,
  remark VARCHAR(255) DEFAULT '',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS dev_printer (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  printer_name VARCHAR(64) NOT NULL,
  printer_type TINYINT DEFAULT 1,
  ip VARCHAR(64) DEFAULT '',
  port INT DEFAULT 9100,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS dev_device (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  device_name VARCHAR(64) NOT NULL,
  device_type VARCHAR(32) DEFAULT '',
  device_sn VARCHAR(64) DEFAULT '',
  status TINYINT DEFAULT 1,
  last_online_at TIMESTAMP NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS dev_kds_config (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  store_id BIGINT NOT NULL,
  kds_name VARCHAR(64) NOT NULL,
  kitchen_types VARCHAR(255) DEFAULT '',
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS pay_channel (
  id BIGINT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  channel_code VARCHAR(32) NOT NULL,
  channel_name VARCHAR(64) NOT NULL,
  pay_type TINYINT DEFAULT 1,
  status TINYINT DEFAULT 1,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted_flag TINYINT DEFAULT 0
);

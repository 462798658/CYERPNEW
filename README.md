# 鲜味坊 · 中小微连锁餐饮 SaaS 收银后台

面向正餐、快餐、火锅业态的多租户连锁餐饮收银后台，覆盖总部管控与门店收银作业。

## 功能模块

- 首页看板：营收、订单、客单价、毛利、翻台率、分时营收、支付汇总、30 天趋势、品类与门店排行
- 营业管理：桌台开台、点餐下单、加菜退菜、多方式结账、挂账、退款、反结账
- 交班日结：开班、交班盘点、日结生成、复核、锁定
- 基础资料：门店、桌台区域、菜品分类、菜品资料（做法/多规格/批量编辑/导入导出）、套餐、桌台、支付方式、附加费
- 会员营销：会员档案、储值充值、积分、优惠券、促销活动
- 报表中心：11 类经营报表，支持日期范围与 CSV 导出
- 库存成本：原料、仓库、供应商、采购/盘点/领用/报损/调拨、配方扣料、库存预警
- 企业挂账：挂账企业、挂账单
- 外卖团购：外卖接单、团购核销、平台对账
- 系统管理：租户、角色、员工、菜单权限、日志、字典、设备

## 技术栈

- 后端：Spring Boot 3.5、Java 17、Spring JDBC、H2（MySQL 模式）/ MySQL、JWT、BCrypt
- 前端：Vue 3、TypeScript、Vite 6、Element Plus、Pinia、Vue Router、ECharts

## 快速开始

```bash
# 1. 构建后端（内含前端静态资源）
cd backend
mvn -s /tmp/mvn-settings.xml -DskipTests package

# 2. 启动服务
java -jar target/chainpos-server-1.0.0.jar --server.port=8080
```

访问 http://localhost:8080

前端二次开发：

```bash
cd frontend
npm install
npm run dev     # 开发服务器，/api 代理到 127.0.0.1:8080
npm run build   # 产物输出到 backend/src/main/resources/static
```

## 演示账号

密码均为 `123456`。

| 账号 | 角色 |
| --- | --- |
| admin | 平台管理员 |
| hqadmin | 总部管理员 |
| finance | 财务 |
| sm01 | 门店店长 |
| cashier01 | 收银员 |
| wh01 | 库管 |

## 文档

- [整体架构](docs/01-整体架构.md)
- [数据库表结构](docs/02-数据库表结构.md)
- [业务结构与功能](docs/03-业务结构与功能.md)
- [菜单清单与权限编码](docs/04-菜单清单.md)
- [交付验收清单](docs/05-交付验收清单.md)
- [桌台区域需求文档](docs/requirements/桌台区域%20需求文档.docx)
- [桌台管理需求文档](docs/requirements/桌台管理%20需求文档.docx)
- [菜品分类需求文档](docs/requirements/菜品分类%20需求文档.docx)
- [菜品资料需求文档](docs/requirements/菜品资料%20需求文档.docx)

## 说明

演示环境使用 H2 内存库，启动时自动建表并初始化演示数据，重启后数据重置。生产部署可切换 MySQL 并接入真实支付、打印与外卖平台。

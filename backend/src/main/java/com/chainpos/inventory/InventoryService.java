package com.chainpos.inventory;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class InventoryService {
    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public InventoryService(JdbcTemplate jdbc, IdGen idGen) {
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

    public Map<String, Object> bills(Integer billType, Integer status, String keyword, String start, String end,
                                     Long storeId, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        StringBuilder where = new StringBuilder(" WHERE b.tenant_id = ? AND b.store_id = ?");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), sid));
        if (billType != null && billType > 0) {
            where.append(" AND b.bill_type = ?");
            args.add(billType);
        }
        if (status != null && status > 0) {
            where.append(" AND b.status = ?");
            args.add(status);
        }
        if (start != null && !start.isBlank()) {
            where.append(" AND b.business_date >= ?");
            args.add(LocalDate.parse(start));
        }
        if (end != null && !end.isBlank()) {
            where.append(" AND b.business_date <= ?");
            args.add(LocalDate.parse(end));
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND b.bill_no LIKE ?");
            args.add("%" + keyword.trim() + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM inv_bill b" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT b.*, w.warehouse_name, u.real_name AS apply_user_name
                FROM inv_bill b LEFT JOIN inv_warehouse w ON w.id = b.warehouse_id
                LEFT JOIN sys_user u ON u.id = b.apply_user_id
                """ + where + " ORDER BY b.id DESC LIMIT ? OFFSET ?", args.toArray());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = SqlUtil.camelRow(r);
            m.put("warehouseName", r.get("warehouse_name"));
            m.put("applyUserName", r.get("apply_user_name"));
            out.add(m);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("records", out);
        return result;
    }

    public Map<String, Object> billDetail(long id) {
        List<Map<String, Object>> bills = jdbc.queryForList("SELECT * FROM inv_bill WHERE id = ? AND tenant_id = ?",
                id, Ctx.tenantId());
        if (bills.isEmpty()) throw new BizException("单据不存在");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bill", SqlUtil.camelRow(bills.get(0)));
        out.put("items", SqlUtil.camelRows(jdbc.queryForList(
                "SELECT * FROM inv_bill_item WHERE bill_id = ? ORDER BY id", id)));
        return out;
    }

    @Transactional
    public Map<String, Object> createBill(Map<String, Object> body) {
        Long sid = resolveStore(SqlUtil.longOf(body.get("storeId")));
        int billType = SqlUtil.intOf(body.get("billType"), 2);
        long warehouseId = SqlUtil.longOf(body.get("warehouseId"));
        if (warehouseId == 0) throw new BizException("请选择仓库");
        List<?> items = body.get("items") instanceof List<?> l ? l : List.of();
        if (items.isEmpty()) throw new BizException("请至少添加一条明细");
        long billId = idGen.next();
        LocalDate bd = body.get("businessDate") == null || String.valueOf(body.get("businessDate")).isBlank()
                ? LocalDate.now() : LocalDate.parse(String.valueOf(body.get("businessDate")).substring(0, 10));
        BigDecimal totalQty = BigDecimal.ZERO, totalAmount = BigDecimal.ZERO;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object o : items) {
            if (!(o instanceof Map<?, ?> m)) continue;
            long materialId = SqlUtil.longOf(m.get("materialId"));
            BigDecimal qty = SqlUtil.dec(m.get("qty"), BigDecimal.ZERO);
            BigDecimal bookQty = SqlUtil.dec(m.get("bookQty"), BigDecimal.ZERO);
            BigDecimal actualQty = SqlUtil.dec(m.get("actualQty"), qty);
            BigDecimal cost = SqlUtil.dec(m.get("costPrice"), BigDecimal.ZERO);
            Map<String, Object> material = jdbc.queryForMap(
                    "SELECT material_name, unit_id, cost_price FROM inv_material WHERE id = ?", materialId);
            if (cost.signum() == 0) cost = SqlUtil.dec(material.get("cost_price"), BigDecimal.ZERO);
            BigDecimal effQty = billType == 1 ? actualQty.subtract(bookQty) : qty;
            BigDecimal amount = effQty.multiply(cost);
            totalQty = totalQty.add(effQty.abs());
            totalAmount = totalAmount.add(amount);
            rows.add(new LinkedHashMap<>(Map.of(
                    "materialId", materialId,
                    "materialName", material.get("material_name"),
                    "unitId", SqlUtil.longOf(material.get("unit_id")),
                    "bookQty", bookQty,
                    "actualQty", actualQty,
                    "qty", qty,
                    "diffQty", actualQty.subtract(bookQty),
                    "costPrice", cost,
                    "amount", amount
            )));
            for (Map.Entry<String, Object> e : rows.get(rows.size() - 1).entrySet()) {
                if (e.getValue() == null) e.setValue("");
            }
        }
        jdbc.update("""
                INSERT INTO inv_bill (id,tenant_id,store_id,bill_no,bill_type,warehouse_id,target_warehouse_id,supplier_id,
                    business_date,total_qty,total_amount,diff_amount,status,apply_user_id,remark,created_at,updated_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,0,1,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)
                """, billId, Ctx.tenantId(), sid,
                "B" + billType + sid + System.currentTimeMillis(), billType, warehouseId,
                SqlUtil.longOf(body.get("targetWarehouseId")), SqlUtil.longOf(body.get("supplierId")),
                bd, totalQty, totalAmount, Ctx.userId(), SqlUtil.str(body.get("remark")));
        for (Map<String, Object> r : rows) {
            jdbc.update("""
                    INSERT INTO inv_bill_item (id,tenant_id,bill_id,material_id,material_name,unit_id,book_qty,actual_qty,qty,
                        diff_qty,cost_price,amount,remark,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                    """, idGen.next(), Ctx.tenantId(), billId, r.get("materialId"), r.get("materialName"),
                    r.get("unitId"), r.get("bookQty"), r.get("actualQty"), r.get("qty"), r.get("diffQty"),
                    r.get("costPrice"), r.get("amount"), "");
        }
        return Map.of("billId", billId, "billNo", "B" + billType + sid + System.currentTimeMillis());
    }

    @Transactional
    public void audit(long id) {
        List<Map<String, Object>> bills = jdbc.queryForList(
                "SELECT * FROM inv_bill WHERE id = ? AND tenant_id = ?", id, Ctx.tenantId());
        if (bills.isEmpty()) throw new BizException("单据不存在");
        Map<String, Object> bill = bills.get(0);
        if (SqlUtil.intOf(bill.get("status"), 1) == 3) throw new BizException("单据已审核");
        long storeId = SqlUtil.longOf(bill.get("store_id"));
        int billType = SqlUtil.intOf(bill.get("bill_type"), 2);
        long warehouseId = SqlUtil.longOf(bill.get("warehouse_id"));
        long targetId = SqlUtil.longOf(bill.get("target_warehouse_id"));
        List<Map<String, Object>> items = jdbc.queryForList("SELECT * FROM inv_bill_item WHERE bill_id = ?", id);
        for (Map<String, Object> item : items) {
            long materialId = SqlUtil.longOf(item.get("material_id"));
            BigDecimal qty = SqlUtil.dec(item.get("qty"), BigDecimal.ZERO);
            BigDecimal actualQty = SqlUtil.dec(item.get("actual_qty"), qty);
            BigDecimal bookQty = SqlUtil.dec(item.get("book_qty"), BigDecimal.ZERO);
            BigDecimal cost = SqlUtil.dec(item.get("cost_price"), BigDecimal.ZERO);
            if (billType == 1) {
                setStock(storeId, warehouseId, materialId, actualQty, cost, "B" + id);
            } else if (billType == 2 || billType == 11 || billType == 7) {
                apply(storeId, warehouseId, materialId, qty, cost, 1, "B" + id);
            } else if (billType == 3 || billType == 5 || billType == 6) {
                apply(storeId, warehouseId, materialId, qty.negate(), cost, 2, "B" + id);
            } else if (billType == 4) {
                apply(storeId, warehouseId, materialId, qty.negate(), cost, 2, "B" + id);
                if (targetId > 0) apply(storeId, targetId, materialId, qty, cost, 1, "B" + id);
            }
        }
        jdbc.update("""
                UPDATE inv_bill SET status = 3, audit_user_id = ?, audit_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, Ctx.userId(), id);
    }

    private void apply(long storeId, long warehouseId, long materialId, BigDecimal delta, BigDecimal cost,
                       int direction, String bizNo) {
        List<Map<String, Object>> stocks = jdbc.queryForList("""
                SELECT * FROM inv_stock WHERE store_id = ? AND warehouse_id = ? AND material_id = ?
                """, storeId, warehouseId, materialId);
        BigDecimal after;
        if (stocks.isEmpty()) {
            after = delta;
            jdbc.update("""
                    INSERT INTO inv_stock (id,tenant_id,store_id,warehouse_id,material_id,qty,cost_price,amount,updated_at)
                    VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                    """, idGen.next(), Ctx.tenantId(), storeId, warehouseId, materialId, after, cost,
                    after.multiply(cost));
        } else {
            Map<String, Object> stock = stocks.get(0);
            after = SqlUtil.dec(stock.get("qty"), BigDecimal.ZERO).add(delta);
            jdbc.update("""
                    UPDATE inv_stock SET qty = ?, cost_price = ?, amount = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?
                    """, after, cost, after.multiply(cost), stock.get("id"));
        }
        jdbc.update("""
                INSERT INTO inv_stock_txn (id,tenant_id,store_id,warehouse_id,material_id,txn_type,direction,qty,qty_after,
                    cost_price,biz_no,created_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                """, idGen.next(), Ctx.tenantId(), storeId, warehouseId, materialId, 1, direction,
                delta.abs(), after, cost, bizNo);
    }

    private void setStock(long storeId, long warehouseId, long materialId, BigDecimal qty, BigDecimal cost, String bizNo) {
        List<Map<String, Object>> stocks = jdbc.queryForList("""
                SELECT * FROM inv_stock WHERE store_id = ? AND warehouse_id = ? AND material_id = ?
                """, storeId, warehouseId, materialId);
        if (stocks.isEmpty()) {
            jdbc.update("""
                    INSERT INTO inv_stock (id,tenant_id,store_id,warehouse_id,material_id,qty,cost_price,amount,updated_at)
                    VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                    """, idGen.next(), Ctx.tenantId(), storeId, warehouseId, materialId, qty, cost, qty.multiply(cost));
        } else {
            jdbc.update("""
                    UPDATE inv_stock SET qty = ?, amount = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?
                    """, qty, qty.multiply(cost), stocks.get(0).get("id"));
        }
        jdbc.update("""
                INSERT INTO inv_stock_txn (id,tenant_id,store_id,warehouse_id,material_id,txn_type,direction,qty,qty_after,
                    cost_price,biz_no,created_at)
                VALUES (?,?,?,?,?,1,3,?,?,?,?,CURRENT_TIMESTAMP)
                """, idGen.next(), Ctx.tenantId(), storeId, warehouseId, materialId, qty, qty, cost, bizNo);
    }

    public List<Map<String, Object>> alerts(Long storeId) {
        Long sid = resolveStore(storeId);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id, m.material_name, m.safety_qty, s.qty, s.cost_price, w.warehouse_name
                FROM inv_stock s JOIN inv_material m ON m.id = s.material_id
                LEFT JOIN inv_warehouse w ON w.id = s.warehouse_id
                WHERE s.tenant_id = ? AND s.store_id = ? AND s.qty <= m.safety_qty
                ORDER BY s.qty ASC LIMIT 20
                """, Ctx.tenantId(), sid);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = SqlUtil.camelRow(r);
            m.put("materialName", r.get("material_name"));
            m.put("safetyQty", r.get("safety_qty"));
            m.put("warehouseName", r.get("warehouse_name"));
            out.add(m);
        }
        return out;
    }
}

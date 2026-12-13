package com.chainpos.inventory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chainpos.common.*;
import com.chainpos.entity.*;
import com.chainpos.mapper.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class InventoryService {
    private final InvBillMapper billMapper;
    private final InvBillItemMapper itemMapper;
    private final InvStockMapper stockMapper;
    private final InvStockTxnMapper txnMapper;
    private final InvMaterialMapper materialMapper;
    private final IdGen idGen;
    private final BizNoGenerator noGen;
    private final JdbcTemplate jdbc;

    public InventoryService(InvBillMapper billMapper, InvBillItemMapper itemMapper,
                            InvStockMapper stockMapper, InvStockTxnMapper txnMapper,
                            InvMaterialMapper materialMapper, IdGen idGen, BizNoGenerator noGen,
                            JdbcTemplate jdbc) {
        this.billMapper = billMapper;
        this.itemMapper = itemMapper;
        this.stockMapper = stockMapper;
        this.txnMapper = txnMapper;
        this.materialMapper = materialMapper;
        this.idGen = idGen;
        this.noGen = noGen;
        this.jdbc = jdbc;
    }

    public Map<String, Object> billPage(Integer billType, String keyword, int pageNum, int pageSize) {
        Long sid = storeId();
        StringBuilder where = new StringBuilder(" WHERE b.tenant_id = ? AND b.store_id = ?");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), sid));
        if (billType != null && billType > 0) {
            where.append(" AND b.bill_type = ?");
            args.add(billType);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND b.bill_no LIKE ?");
            args.add("%" + keyword + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM inv_bill b" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT b.*, w.warehouse_name, u.real_name AS apply_user_name
                FROM inv_bill b LEFT JOIN inv_warehouse w ON w.id = b.warehouse_id
                LEFT JOIN sys_user u ON u.id = b.apply_user_id
                """ + where + " ORDER BY b.id DESC LIMIT ? OFFSET ?", args.toArray());
        for (Map<String, Object> row : rows) {
            row.put("warehouseName", row.get("warehouse_name"));
            row.put("applyUserName", row.get("apply_user_name"));
        }
        return Map.of("total", total, "records", rows);
    }

    @Transactional
    public Map<String, Object> createBill(Map<String, Object> body) {
        Long sid = storeId();
        int billType = intOf(body.get("billType"), 2);
        InvBill bill = new InvBill();
        bill.setId(idGen.next());
        bill.setTenantId(Ctx.tenantId());
        bill.setStoreId(sid);
        bill.setBillNo(noGen.billNo("B" + billType));
        bill.setBillType(billType);
        bill.setWarehouseId(longOf(body.get("warehouseId")));
        bill.setTargetWarehouseId(longOf(body.get("targetWarehouseId")));
        bill.setSupplierId(longOf(body.get("supplierId")));
        bill.setBusinessDate(LocalDate.now());
        bill.setTotalQty(BigDecimal.ZERO);
        bill.setTotalAmount(BigDecimal.ZERO);
        bill.setDiffAmount(BigDecimal.ZERO);
        bill.setStatus(1);
        bill.setApplyUserId(Ctx.userId());
        bill.setRemark(str(body.get("remark")));
        bill.setCreatedAt(LocalDateTime.now());
        billMapper.insert(bill);
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<?> items = body.get("items") instanceof List<?> l ? l : List.of();
        for (Object o : items) {
            if (!(o instanceof Map<?, ?> m)) {
                continue;
            }
            Long materialId = longOf(m.get("materialId"));
            InvMaterial material = materialMapper.selectById(materialId);
            BigDecimal qty = dec(m.get("qty"), BigDecimal.ZERO);
            if (materialId == 0 || qty.signum() == 0) {
                continue;
            }
            BigDecimal cost = dec(m.get("costPrice"),
                    material != null && material.getCostPrice() != null ? material.getCostPrice() : BigDecimal.ZERO);
            InvBillItem item = new InvBillItem();
            item.setId(idGen.next());
            item.setTenantId(Ctx.tenantId());
            item.setBillId(bill.getId());
            item.setMaterialId(materialId);
            item.setMaterialName(material == null ? "" : material.getMaterialName());
            item.setUnitId(material == null ? 0L : material.getUnitId());
            item.setBookQty(dec(m.get("bookQty"), BigDecimal.ZERO));
            item.setActualQty(dec(m.get("actualQty"), qty));
            item.setQty(qty);
            item.setDiffQty(dec(m.get("diffQty"), BigDecimal.ZERO));
            item.setCostPrice(cost);
            BigDecimal amount = qty.abs().multiply(cost).setScale(2, RoundingMode.HALF_UP);
            item.setAmount(amount);
            item.setRemark(str(m.get("remark")));
            item.setCreatedAt(LocalDateTime.now());
            itemMapper.insert(item);
            totalQty = totalQty.add(qty.abs());
            totalAmount = totalAmount.add(amount);
        }
        bill.setTotalQty(totalQty);
        bill.setTotalAmount(totalAmount);
        billMapper.updateById(bill);
        return Map.of("billId", bill.getId(), "billNo", bill.getBillNo());
    }

    @Transactional
    public Map<String, Object> audit(Long billId) {
        InvBill bill = billMapper.selectById(billId);
        if (bill == null) {
            throw new BizException("单据不存在");
        }
        if (bill.getStatus() != 1) {
            throw new BizException("仅待审核单据可审核");
        }
        List<InvBillItem> items = itemMapper.selectList(new LambdaQueryWrapper<InvBillItem>()
                .eq(InvBillItem::getBillId, billId));
        for (InvBillItem item : items) {
            applyStock(bill, item);
        }
        bill.setStatus(3);
        bill.setAuditUserId(Ctx.userId());
        bill.setAuditAt(LocalDateTime.now());
        bill.setExecuteAt(LocalDateTime.now());
        billMapper.updateById(bill);
        return Map.of("billId", billId, "status", 3, "totalAmount", bill.getTotalAmount());
    }

    private void applyStock(InvBill bill, InvBillItem item) {
        int type = bill.getBillType();
        if (type == 8) {
            updateCost(bill, item);
            return;
        }
        if (type == 10 || type == 11) {
            return;
        }
        if (type == 4 || type == 9) {
            change(bill, item, item.getQty().negate(), 6, 1);
            change(bill, item, item.getQty(), 6, 1, bill.getTargetWarehouseId());
            return;
        }
        if (type == 1) {
            BigDecimal actual = item.getActualQty() == null ? BigDecimal.ZERO : item.getActualQty();
            InvStock stock = findStock(bill.getStoreId(), bill.getWarehouseId(), item.getMaterialId());
            BigDecimal before = stock == null ? BigDecimal.ZERO : nz(stock.getQty());
            change(bill, item, actual.subtract(before), 5, actual.compareTo(before) >= 0 ? 1 : 2);
            return;
        }
        int sign = switch (type) {
            case 2 -> 1;
            case 3, 5, 6, 7 -> -1;
            default -> 1;
        };
        int direction = sign > 0 ? 1 : 2;
        int txnType = switch (type) {
            case 2 -> 1;
            case 3 -> 2;
            case 5 -> 3;
            case 6 -> 4;
            case 7 -> 5;
            default -> 1;
        };
        change(bill, item, item.getQty().multiply(BigDecimal.valueOf(sign)), txnType, direction);
    }

    private void change(InvBill bill, InvBillItem item, BigDecimal delta, int txnType, int direction) {
        change(bill, item, delta, txnType, direction, bill.getWarehouseId());
    }

    private void change(InvBill bill, InvBillItem item, BigDecimal delta, int txnType, int direction, Long warehouseId) {
        InvStock stock = findStock(bill.getStoreId(), warehouseId, item.getMaterialId());
        if (stock == null) {
            stock = new InvStock();
            stock.setId(idGen.next());
            stock.setTenantId(Ctx.tenantId());
            stock.setStoreId(bill.getStoreId());
            stock.setWarehouseId(warehouseId);
            stock.setMaterialId(item.getMaterialId());
            stock.setQty(BigDecimal.ZERO);
            stock.setLockedQty(BigDecimal.ZERO);
            stock.setCostPrice(item.getCostPrice());
            stock.setAmount(BigDecimal.ZERO);
        }
        BigDecimal before = nz(stock.getQty());
        BigDecimal cost = nz(stock.getCostPrice());
        if (txnType == 1 && delta.signum() > 0 && item.getCostPrice().signum() > 0) {
            BigDecimal oldAmount = before.multiply(cost);
            BigDecimal newAmount = oldAmount.add(delta.multiply(item.getCostPrice()));
            BigDecimal newQty = before.add(delta);
            cost = newQty.signum() == 0 ? item.getCostPrice()
                    : newAmount.divide(newQty, 4, RoundingMode.HALF_UP);
            stock.setCostPrice(cost);
        }
        stock.setQty(before.add(delta));
        stock.setAmount(nz(stock.getQty()).multiply(cost).setScale(2, RoundingMode.HALF_UP));
        if (txnType == 1) {
            stock.setLastInAt(LocalDateTime.now());
        } else {
            stock.setLastOutAt(LocalDateTime.now());
        }
        stock.setUpdatedAt(LocalDateTime.now());
        if (stockMapper.selectById(stock.getId()) == null) {
            stockMapper.insert(stock);
        } else {
            stockMapper.updateById(stock);
        }
        InvStockTxn txn = new InvStockTxn();
        txn.setId(idGen.next());
        txn.setTenantId(Ctx.tenantId());
        txn.setStoreId(bill.getStoreId());
        txn.setWarehouseId(warehouseId);
        txn.setMaterialId(item.getMaterialId());
        txn.setTxnNo(noGen.txnNo("ST"));
        txn.setTxnType(txnType);
        txn.setBizType("BILL");
        txn.setBizId(bill.getId());
        txn.setBizNo(bill.getBillNo());
        txn.setDirection(direction);
        txn.setQty(delta);
        txn.setCostPrice(cost);
        txn.setAmount(delta.multiply(cost).setScale(2, RoundingMode.HALF_UP));
        txn.setQtyBefore(before);
        txn.setQtyAfter(stock.getQty());
        txn.setOperatorId(Ctx.userId());
        txn.setRemark("库存单据审核");
        txn.setCreatedAt(LocalDateTime.now());
        txnMapper.insert(txn);
    }

    private void updateCost(InvBill bill, InvBillItem item) {
        InvStock stock = findStock(bill.getStoreId(), bill.getWarehouseId(), item.getMaterialId());
        if (stock == null) {
            return;
        }
        stock.setCostPrice(item.getCostPrice());
        stock.setAmount(nz(stock.getQty()).multiply(item.getCostPrice()).setScale(2, RoundingMode.HALF_UP));
        stockMapper.updateById(stock);
        InvStockTxn txn = new InvStockTxn();
        txn.setId(idGen.next());
        txn.setTenantId(Ctx.tenantId());
        txn.setStoreId(bill.getStoreId());
        txn.setWarehouseId(bill.getWarehouseId());
        txn.setMaterialId(item.getMaterialId());
        txn.setTxnNo(noGen.txnNo("ST"));
        txn.setTxnType(10);
        txn.setBizType("BILL");
        txn.setBizId(bill.getId());
        txn.setBizNo(bill.getBillNo());
        txn.setDirection(0);
        txn.setQty(BigDecimal.ZERO);
        txn.setCostPrice(item.getCostPrice());
        txn.setAmount(BigDecimal.ZERO);
        txn.setQtyBefore(nz(stock.getQty()));
        txn.setQtyAfter(nz(stock.getQty()));
        txn.setOperatorId(Ctx.userId());
        txn.setRemark("成本变更");
        txn.setCreatedAt(LocalDateTime.now());
        txnMapper.insert(txn);
    }

    private InvStock findStock(Long storeId, Long warehouseId, Long materialId) {
        return stockMapper.selectOne(new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getStoreId, storeId)
                .eq(warehouseId != null && warehouseId > 0, InvStock::getWarehouseId, warehouseId)
                .eq(InvStock::getMaterialId, materialId)
                .last("LIMIT 1"));
    }

    public List<Map<String, Object>> alerts() {
        Long sid = storeId();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id, m.material_name, s.qty, s.cost_price,
                       w.warehouse_name
                FROM inv_stock s LEFT JOIN inv_material m ON m.id = s.material_id
                LEFT JOIN inv_warehouse w ON w.id = s.warehouse_id
                WHERE s.tenant_id = ? AND s.store_id = ? AND s.qty <= 10 ORDER BY s.qty ASC
                """, Ctx.tenantId(), sid);
        for (Map<String, Object> row : rows) {
            row.put("materialName", row.get("material_name"));
            row.put("costPrice", row.get("cost_price"));
            row.put("warehouseName", row.get("warehouse_name"));
        }
        return rows;
    }

    private Long storeId() {
        Long sid = Ctx.currentStoreId();
        if (sid == null || sid == 0) {
            throw new BizException("请先选择门店");
        }
        if (!Ctx.hasStore(sid)) {
            throw new BizException(403, "无权访问该门店");
        }
        return sid;
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private BigDecimal dec(Object v, BigDecimal def) {
        if (v == null || String.valueOf(v).isBlank()) {
            return def;
        }
        try {
            return new BigDecimal(String.valueOf(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private Long longOf(Object v) {
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return 0L;
        }
    }

    private int intOf(Object v, int def) {
        try {
            return Integer.parseInt(String.valueOf(v));
        } catch (Exception e) {
            return def;
        }
    }

    private String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}

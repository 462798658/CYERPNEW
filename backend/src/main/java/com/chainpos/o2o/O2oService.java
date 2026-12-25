package com.chainpos.o2o;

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
public class O2oService {
    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public O2oService(JdbcTemplate jdbc, IdGen idGen) {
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

    public Map<String, Object> orders(Integer status, String keyword, Long storeId, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        StringBuilder where = new StringBuilder(" WHERE tenant_id = ? AND store_id = ?");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), sid));
        if (status != null && status >= 0) {
            where.append(" AND order_status = ?");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (platform_order_no LIKE ? OR receiver_name LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM trade_o2o_order" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM trade_o2o_order" + where + " ORDER BY id DESC LIMIT ? OFFSET ?", args.toArray());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("records", SqlUtil.camelRows(rows));
        return out;
    }

    @Transactional
    public void accept(long id) {
        Map<String, Object> order = mustOrder(id);
        if (SqlUtil.intOf(order.get("order_status"), 0) != 0) throw new BizException("仅待接单订单可接单");
        jdbc.update("UPDATE trade_o2o_order SET order_status = 1, accept_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ?", id);
    }

    @Transactional
    public void reject(long id, String reason) {
        Map<String, Object> order = mustOrder(id);
        if (SqlUtil.intOf(order.get("order_status"), 0) != 0) throw new BizException("仅待接单订单可拒单");
        jdbc.update("""
                UPDATE trade_o2o_order SET order_status = 5, cancel_reason = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?
                """, reason, id);
    }

    @Transactional
    public void finish(long id) {
        Map<String, Object> order = mustOrder(id);
        int status = SqlUtil.intOf(order.get("order_status"), 0);
        if (status != 1 && status != 2) throw new BizException("当前状态不能完成出餐");
        jdbc.update("UPDATE trade_o2o_order SET order_status = 4, finish_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP WHERE id = ?", id);
    }

    private Map<String, Object> mustOrder(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM trade_o2o_order WHERE id = ? AND tenant_id = ?", id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("外卖订单不存在");
        return rows.get(0);
    }

    public Map<String, Object> vouchers(Integer status, Long storeId, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        StringBuilder where = new StringBuilder(" WHERE tenant_id = ? AND store_id = ?");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), sid));
        if (status != null && status >= 0) {
            where.append(" AND status = ?");
            args.add(status);
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM trade_groupon_voucher" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM trade_groupon_voucher" + where + " ORDER BY id DESC LIMIT ? OFFSET ?", args.toArray());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("records", SqlUtil.camelRows(rows));
        return out;
    }

    @Transactional
    public Map<String, Object> verifyVoucher(Map<String, Object> body) {
        String code = SqlUtil.str(body.get("voucherCode"));
        if (code.isBlank()) throw new BizException("请输入券码");
        Long sid = resolveStore(SqlUtil.longOf(body.get("storeId")));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM trade_groupon_voucher WHERE voucher_code = ? AND tenant_id = ?
                """, code, Ctx.tenantId());
        BigDecimal amount = SqlUtil.dec(body.get("faceAmount"), BigDecimal.ZERO);
        long id;
        if (!rows.isEmpty()) {
            Map<String, Object> v = rows.get(0);
            if (SqlUtil.intOf(v.get("status"), 0) == 1) throw new BizException("该券已核销");
            if (SqlUtil.intOf(v.get("status"), 0) == 2) throw new BizException("该券已撤销");
            id = SqlUtil.longOf(v.get("id"));
            amount = SqlUtil.dec(v.get("face_amount"), amount);
            jdbc.update("""
                    UPDATE trade_groupon_voucher SET status = 1, verify_at = CURRENT_TIMESTAMP, verify_by = ?,
                        business_date = ?, verify_amount = ?, platform = ?, voucher_name = ?
                    WHERE id = ?
                    """, Ctx.userId(), LocalDate.now(), amount,
                    SqlUtil.str(body.get("platform")).isBlank() ? v.get("platform") : SqlUtil.str(body.get("platform")),
                    SqlUtil.str(body.get("voucherName")).isBlank() ? v.get("voucher_name") : SqlUtil.str(body.get("voucherName")), id);
        } else {
            id = idGen.next();
            jdbc.update("""
                    INSERT INTO trade_groupon_voucher (id,tenant_id,store_id,business_date,platform,voucher_code,voucher_name,
                        face_amount,verify_amount,status,verify_at,verify_by,created_at)
                    VALUES (?,?,?,?,?,?,?,?,?,1,CURRENT_TIMESTAMP,?,CURRENT_TIMESTAMP)
                    """, id, Ctx.tenantId(), sid, LocalDate.now(),
                    SqlUtil.str(body.get("platform")).isBlank() ? "MEITUAN" : SqlUtil.str(body.get("platform")),
                    code, SqlUtil.str(body.get("voucherName")), amount, amount, Ctx.userId());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("amount", amount);
        out.put("voucherCode", code);
        return out;
    }

    @Transactional
    public void reverseVoucher(long id, String reason) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM trade_groupon_voucher WHERE id = ? AND tenant_id = ?", id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("券记录不存在");
        if (SqlUtil.intOf(rows.get(0).get("status"), 0) != 1) throw new BizException("仅已核销券可撤销");
        jdbc.update("""
                UPDATE trade_groupon_voucher SET status = 2, reverse_at = CURRENT_TIMESTAMP, reverse_reason = ?
                WHERE id = ?
                """, reason, id);
    }
}

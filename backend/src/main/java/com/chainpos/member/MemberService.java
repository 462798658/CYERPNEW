package com.chainpos.member;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MemberService {
    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public MemberService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    @Transactional
    public Map<String, Object> recharge(long memberId, BigDecimal amount, Integer payType) {
        if (amount == null || amount.signum() <= 0) throw new BizException("充值金额必须大于 0");
        List<Map<String, Object>> members = jdbc.queryForList(
                "SELECT * FROM mem_member WHERE id = ? AND tenant_id = ?", memberId, Ctx.tenantId());
        if (members.isEmpty()) throw new BizException("会员不存在");
        Map<String, Object> m = members.get(0);
        BigDecimal gift = BigDecimal.ZERO;
        List<Map<String, Object>> rules = jdbc.queryForList("""
                SELECT * FROM mem_recharge_rule WHERE tenant_id = ? AND status = 1 AND recharge_amount <= ?
                ORDER BY recharge_amount DESC LIMIT 1
                """, Ctx.tenantId(), amount);
        if (!rules.isEmpty()) {
            gift = SqlUtil.dec(rules.get(0).get("gift_amount"), BigDecimal.ZERO);
            if (gift.signum() == 0) {
                gift = amount.multiply(SqlUtil.dec(rules.get(0).get("gift_ratio"), BigDecimal.ZERO));
            }
        }
        BigDecimal balance = SqlUtil.dec(m.get("balance"), BigDecimal.ZERO).add(amount);
        BigDecimal giftBalance = SqlUtil.dec(m.get("gift_balance"), BigDecimal.ZERO).add(gift);
        jdbc.update("""
                UPDATE mem_member SET balance = ?, gift_balance = ?, points = points + ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, balance, giftBalance, amount.intValue(), memberId);
        long txnId = idGen.next();
        BigDecimal total = balance.add(giftBalance);
        jdbc.update("""
                INSERT INTO mem_wallet_txn (id,tenant_id,store_id,member_id,txn_no,txn_type,amount,gift_amount,balance_after,remark,created_at)
                VALUES (?,?,?,?,?,1,?,?,?,?,CURRENT_TIMESTAMP)
                """, txnId, Ctx.tenantId(), Ctx.currentStoreId(), memberId,
                "RC" + System.currentTimeMillis(), amount, gift, total,
                "收银台充值(" + (payType == null ? "现金" : payType) + ")");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("memberId", memberId);
        out.put("amount", amount);
        out.put("giftAmount", gift);
        out.put("balance", balance);
        out.put("giftBalance", giftBalance);
        return out;
    }

    @Transactional
    public Map<String, Object> adjust(long memberId, String field, BigDecimal value, String remark) {
        List<Map<String, Object>> members = jdbc.queryForList(
                "SELECT * FROM mem_member WHERE id = ? AND tenant_id = ?", memberId, Ctx.tenantId());
        if (members.isEmpty()) throw new BizException("会员不存在");
        Map<String, Object> m = members.get(0);
        if ("points".equals(field)) {
            long points = SqlUtil.longOf(m.get("points")) + value.longValue();
            jdbc.update("UPDATE mem_member SET points = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", points, memberId);
            jdbc.update("""
                    INSERT INTO mem_point_txn (id,tenant_id,store_id,member_id,txn_no,txn_type,points,points_after,remark,created_at)
                    VALUES (?,?,?,?,?,1,?,?,?,CURRENT_TIMESTAMP)
                    """, idGen.next(), Ctx.tenantId(), Ctx.currentStoreId(), memberId,
                    "PT" + System.currentTimeMillis(), value.longValue(), points, remark);
        } else {
            BigDecimal balance = SqlUtil.dec(m.get("balance"), BigDecimal.ZERO).add(value);
            jdbc.update("UPDATE mem_member SET balance = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", balance, memberId);
            jdbc.update("""
                    INSERT INTO mem_wallet_txn (id,tenant_id,store_id,member_id,txn_no,txn_type,amount,gift_amount,balance_after,remark,created_at)
                    VALUES (?,?,?,?,?,2,?,0,?,?,CURRENT_TIMESTAMP)
                    """, idGen.next(), Ctx.tenantId(), Ctx.currentStoreId(), memberId,
                    "AJ" + System.currentTimeMillis(), value, balance, remark);
        }
        return Map.of("memberId", memberId, "ok", true);
    }

    public List<Map<String, Object>> walletTxns(long memberId) {
        return SqlUtil.camelRows(jdbc.queryForList("""
                SELECT * FROM mem_wallet_txn WHERE member_id = ? AND tenant_id = ? ORDER BY id DESC LIMIT 100
                """, memberId, Ctx.tenantId()));
    }

    public List<Map<String, Object>> coupons(long memberId) {
        return SqlUtil.camelRows(jdbc.queryForList("""
                SELECT * FROM mem_coupon WHERE member_id = ? AND tenant_id = ? AND deleted_flag = 0 ORDER BY id DESC
                """, memberId, Ctx.tenantId()));
    }

    @Transactional
    public Map<String, Object> verifyCoupon(String code, Long orderId) {
        if (code == null || code.isBlank()) throw new BizException("请输入券码");
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM mem_coupon WHERE coupon_code = ? AND tenant_id = ? AND deleted_flag = 0
                """, code.trim(), Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("优惠券不存在");
        Map<String, Object> c = rows.get(0);
        int status = SqlUtil.intOf(c.get("status"), 0);
        if (status == 1) throw new BizException("优惠券已使用");
        if (status == 2) throw new BizException("优惠券已过期");
        jdbc.update("""
                UPDATE mem_coupon SET status = 1, used_at = CURRENT_TIMESTAMP, used_store_id = ?, order_id = ?
                WHERE id = ?
                """, Ctx.currentStoreId(), orderId == null ? 0 : orderId, c.get("id"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("couponCode", code);
        out.put("couponName", c.get("coupon_name"));
        out.put("faceAmount", c.get("face_amount"));
        return out;
    }
}

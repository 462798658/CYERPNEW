package com.chainpos.member;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chainpos.common.*;
import com.chainpos.entity.*;
import com.chainpos.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class MemberService {
    private final MemMemberMapper memberMapper;
    private final MemWalletTxnMapper walletMapper;
    private final MemPointTxnMapper pointMapper;
    private final MemCouponMapper couponMapper;
    private final MemCouponTemplateMapper templateMapper;
    private final MemRechargeRuleMapper rechargeRuleMapper;
    private final IdGen idGen;
    private final BizNoGenerator noGen;

    public MemberService(MemMemberMapper memberMapper, MemWalletTxnMapper walletMapper,
                         MemPointTxnMapper pointMapper, MemCouponMapper couponMapper,
                         MemCouponTemplateMapper templateMapper, MemRechargeRuleMapper rechargeRuleMapper,
                         IdGen idGen, BizNoGenerator noGen) {
        this.memberMapper = memberMapper;
        this.walletMapper = walletMapper;
        this.pointMapper = pointMapper;
        this.couponMapper = couponMapper;
        this.templateMapper = templateMapper;
        this.rechargeRuleMapper = rechargeRuleMapper;
        this.idGen = idGen;
        this.noGen = noGen;
    }

    public Map<String, Object> detail(Long id) {
        MemMember m = memberMapper.selectById(id);
        if (m == null) {
            throw new BizException(404, "会员不存在");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("member", m);
        out.put("walletTxns", walletMapper.selectList(new LambdaQueryWrapper<MemWalletTxn>()
                .eq(MemWalletTxn::getMemberId, id).orderByDesc(MemWalletTxn::getId).last("LIMIT 20")));
        out.put("pointTxns", pointMapper.selectList(new LambdaQueryWrapper<MemPointTxn>()
                .eq(MemPointTxn::getMemberId, id).orderByDesc(MemPointTxn::getId).last("LIMIT 20")));
        out.put("coupons", couponMapper.selectList(new LambdaQueryWrapper<MemCoupon>()
                .eq(MemCoupon::getMemberId, id).orderByDesc(MemCoupon::getId).last("LIMIT 20")));
        return out;
    }

    @Transactional
    public Map<String, Object> recharge(Map<String, Object> body) {
        Long memberId = longOf(body.get("memberId"));
        MemMember member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BizException("会员不存在");
        }
        BigDecimal amount = dec(body.get("amount"), BigDecimal.ZERO);
        if (amount.signum() <= 0) {
            throw new BizException("充值金额必须大于 0");
        }
        BigDecimal gift = dec(body.get("giftAmount"), autoGift(amount));
        BigDecimal before = nz(member.getBalance());
        BigDecimal giftBefore = nz(member.getGiftBalance());
        member.setBalance(before.add(amount));
        member.setGiftBalance(giftBefore.add(gift));
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(member);
        MemWalletTxn txn = new MemWalletTxn();
        txn.setId(idGen.next());
        txn.setTenantId(Ctx.tenantId());
        txn.setStoreId(Ctx.currentStoreId());
        txn.setMemberId(memberId);
        txn.setTxnNo(noGen.txnNo("W"));
        txn.setTxnType(1);
        txn.setAmount(amount.add(gift));
        txn.setPrincipalAmount(amount);
        txn.setGiftAmount(gift);
        txn.setBalanceBefore(before.add(giftBefore));
        txn.setBalanceAfter(nz(member.getBalance()).add(nz(member.getGiftBalance())));
        txn.setPayMethod(str(body.get("payMethod")));
        txn.setOperatorId(Ctx.userId());
        txn.setRemark(str(body.get("remark")));
        txn.setCreatedAt(LocalDateTime.now());
        walletMapper.insert(txn);
        if (gift.signum() > 0) {
            MemWalletTxn giftTxn = new MemWalletTxn();
            giftTxn.setId(idGen.next());
            giftTxn.setTenantId(Ctx.tenantId());
            giftTxn.setStoreId(Ctx.currentStoreId());
            giftTxn.setMemberId(memberId);
            giftTxn.setTxnNo(noGen.txnNo("W"));
            giftTxn.setTxnType(2);
            giftTxn.setAmount(gift);
            giftTxn.setPrincipalAmount(BigDecimal.ZERO);
            giftTxn.setGiftAmount(gift);
            giftTxn.setBalanceBefore(nz(member.getBalance()).add(giftBefore));
            giftTxn.setBalanceAfter(nz(member.getBalance()).add(nz(member.getGiftBalance())));
            giftTxn.setOrderId(null);
            giftTxn.setOperatorId(Ctx.userId());
            giftTxn.setRemark("充值赠送");
            giftTxn.setCreatedAt(LocalDateTime.now());
            walletMapper.insert(giftTxn);
        }
        return Map.of("memberId", memberId, "balance", member.getBalance(),
                "giftBalance", member.getGiftBalance(), "giftAmount", gift);
    }

    private BigDecimal autoGift(BigDecimal amount) {
        List<MemRechargeRule> rules = rechargeRuleMapper.selectList(new LambdaQueryWrapper<MemRechargeRule>()
                .eq(MemRechargeRule::getStatus, 1).orderByDesc(MemRechargeRule::getRechargeAmount));
        for (MemRechargeRule r : rules) {
            if (r.getRechargeAmount() != null && amount.compareTo(r.getRechargeAmount()) >= 0) {
                if (r.getGiftAmount() != null) {
                    return r.getGiftAmount();
                }
                if (r.getGiftRatio() != null) {
                    return amount.multiply(r.getGiftRatio()).setScale(2, RoundingMode.HALF_UP);
                }
            }
        }
        return BigDecimal.ZERO;
    }

    @Transactional
    public Map<String, Object> adjust(Map<String, Object> body) {
        Long memberId = longOf(body.get("memberId"));
        MemMember member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BizException("会员不存在");
        }
        BigDecimal balanceChange = dec(body.get("balanceChange"), BigDecimal.ZERO);
        int pointChange = intOf(body.get("pointChange"), 0);
        if (balanceChange.signum() != 0) {
            BigDecimal before = nz(member.getBalance());
            BigDecimal after = before.add(balanceChange);
            if (after.signum() < 0) {
                throw new BizException("调整后余额不能为负");
            }
            member.setBalance(after);
            MemWalletTxn txn = new MemWalletTxn();
            txn.setId(idGen.next());
            txn.setTenantId(Ctx.tenantId());
            txn.setStoreId(Ctx.currentStoreId());
            txn.setMemberId(memberId);
            txn.setTxnNo(noGen.txnNo("W"));
            txn.setTxnType(6);
            txn.setAmount(balanceChange);
            txn.setPrincipalAmount(balanceChange);
            txn.setGiftAmount(BigDecimal.ZERO);
            txn.setBalanceBefore(before);
            txn.setBalanceAfter(after);
            txn.setOperatorId(Ctx.userId());
            txn.setRemark(str(body.get("remark")));
            txn.setCreatedAt(LocalDateTime.now());
            walletMapper.insert(txn);
        }
        if (pointChange != 0) {
            long before = member.getPoints() == null ? 0L : member.getPoints();
            if (before + pointChange < 0) {
                throw new BizException("调整后积分不能为负");
            }
            member.setPoints(before + pointChange);
            MemPointTxn txn = new MemPointTxn();
            txn.setId(idGen.next());
            txn.setTenantId(Ctx.tenantId());
            txn.setStoreId(Ctx.currentStoreId());
            txn.setMemberId(memberId);
            txn.setTxnNo(noGen.txnNo("PT"));
            txn.setTxnType(5);
            txn.setPoints((long) pointChange);
            txn.setPointsBefore(before);
            txn.setPointsAfter(before + pointChange);
            txn.setOperatorId(Ctx.userId());
            txn.setRemark(str(body.get("remark")));
            txn.setCreatedAt(LocalDateTime.now());
            pointMapper.insert(txn);
        }
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(member);
        return Map.of("memberId", memberId, "balance", member.getBalance(), "points", member.getPoints());
    }

    @Transactional
    public Map<String, Object> issueCoupon(Map<String, Object> body) {
        Long templateId = longOf(body.get("templateId"));
        Long memberId = longOf(body.get("memberId"));
        MemCouponTemplate tpl = templateMapper.selectById(templateId);
        if (tpl == null) {
            throw new BizException("优惠券模板不存在");
        }
        MemCoupon coupon = new MemCoupon();
        coupon.setId(idGen.next());
        coupon.setTenantId(Ctx.tenantId());
        coupon.setMemberId(memberId);
        coupon.setTemplateId(templateId);
        coupon.setCouponCode("CP" + System.currentTimeMillis() + (int) (Math.random() * 900 + 100));
        coupon.setCouponName(tpl.getCouponName());
        coupon.setFaceValue(tpl.getFaceValue());
        coupon.setThresholdAmount(tpl.getThresholdAmount());
        coupon.setStatus(0);
        coupon.setReceiveAt(LocalDateTime.now());
        coupon.setValidStart(LocalDateTime.now());
        coupon.setValidEnd(LocalDateTime.now().plusDays(tpl.getValidDays() == null ? 30 : tpl.getValidDays()));
        coupon.setGrantSource(2);
        coupon.setCreatedAt(LocalDateTime.now());
        couponMapper.insert(coupon);
        return Map.of("couponId", coupon.getId(), "couponCode", coupon.getCouponCode());
    }

    @Transactional
    public Map<String, Object> verifyCoupon(String code, String action) {
        MemCoupon coupon = couponMapper.selectOne(new LambdaQueryWrapper<MemCoupon>()
                .eq(MemCoupon::getCouponCode, code).last("LIMIT 1"));
        if (coupon == null) {
            throw new BizException("券码不存在");
        }
        if ("verify".equals(action)) {
            if (coupon.getStatus() != 0) {
                throw new BizException("优惠券已使用或不可用");
            }
            coupon.setStatus(1);
            coupon.setUsedAt(LocalDateTime.now());
            coupon.setUsedStoreId(Ctx.currentStoreId());
        } else if ("reverse".equals(action)) {
            if (coupon.getStatus() != 1) {
                throw new BizException("仅已核销券可撤销");
            }
            coupon.setStatus(0);
            coupon.setUsedAt(null);
        }
        couponMapper.updateById(coupon);
        return Map.of("couponCode", coupon.getCouponCode(), "status", coupon.getStatus());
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

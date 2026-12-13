package com.chainpos.member;

import com.chainpos.common.Result;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/member")
public class MemberController {
    private final MemberService service;

    public MemberController(MemberService service) {
        this.service = service;
    }

    @PostMapping("/recharge")
    @RequirePerm("member:recharge:create")
    public Result<Map<String, Object>> recharge(@RequestBody Map<String, Object> body) {
        return Result.ok(service.recharge(SqlUtil.longOf(body.get("memberId")),
                SqlUtil.dec(body.get("amount"), BigDecimal.ZERO), SqlUtil.intOf(body.get("payType"), 1)));
    }

    @PostMapping("/adjust")
    @RequirePerm("member:member:adjust")
    public Result<Map<String, Object>> adjust(@RequestBody Map<String, Object> body) {
        return Result.ok(service.adjust(SqlUtil.longOf(body.get("memberId")),
                SqlUtil.str(body.get("field")).isBlank() ? "balance" : SqlUtil.str(body.get("field")),
                SqlUtil.dec(body.get("value"), BigDecimal.ZERO), SqlUtil.str(body.get("remark"))));
    }

    @GetMapping("/{id}/wallet-txns")
    @RequirePerm("member:member:list")
    public Result<List<Map<String, Object>>> walletTxns(@PathVariable Long id) {
        return Result.ok(service.walletTxns(id));
    }

    @GetMapping("/{id}/coupons")
    @RequirePerm("member:member:list")
    public Result<List<Map<String, Object>>> coupons(@PathVariable Long id) {
        return Result.ok(service.coupons(id));
    }

    @PostMapping("/coupon/verify")
    @RequirePerm("member:coupon:verify")
    public Result<Map<String, Object>> verifyCoupon(@RequestBody Map<String, Object> body) {
        return Result.ok(service.verifyCoupon(SqlUtil.str(body.get("couponCode")),
                SqlUtil.longOf(body.get("orderId"))));
    }
}

package com.chainpos.member;

import com.chainpos.common.Result;
import com.chainpos.security.RequirePerm;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/member")
public class MemberController {
    private final MemberService service;

    public MemberController(MemberService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    @RequirePerm("member:member:list")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(service.detail(id));
    }

    @PostMapping("/recharge")
    @RequirePerm("member:recharge:create")
    public Result<Map<String, Object>> recharge(@RequestBody Map<String, Object> body) {
        return Result.ok(service.recharge(body));
    }

    @PostMapping("/adjust")
    @RequirePerm("member:member:adjust")
    public Result<Map<String, Object>> adjust(@RequestBody Map<String, Object> body) {
        return Result.ok(service.adjust(body));
    }

    @PostMapping("/coupons/issue")
    @RequirePerm("member:coupon:list")
    public Result<Map<String, Object>> issue(@RequestBody Map<String, Object> body) {
        return Result.ok(service.issueCoupon(body));
    }

    @PostMapping("/coupons/verify")
    @RequirePerm("member:coupon:verify")
    public Result<Map<String, Object>> verify(@RequestBody Map<String, Object> body) {
        return Result.ok(service.verifyCoupon(String.valueOf(body.get("couponCode")), "verify"));
    }

    @PostMapping("/coupons/reverse")
    @RequirePerm("member:coupon:verify")
    public Result<Map<String, Object>> reverse(@RequestBody Map<String, Object> body) {
        return Result.ok(service.verifyCoupon(String.valueOf(body.get("couponCode")), "reverse"));
    }
}

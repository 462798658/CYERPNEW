package com.chainpos.o2o;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.Result;
import com.chainpos.entity.TradeGrouponVoucher;
import com.chainpos.entity.TradeO2oOrder;
import com.chainpos.mapper.TradeGrouponVoucherMapper;
import com.chainpos.mapper.TradeO2oOrderMapper;
import com.chainpos.security.RequirePerm;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/o2o")
public class O2oController {
    private final TradeO2oOrderMapper orderMapper;
    private final TradeGrouponVoucherMapper voucherMapper;
    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public O2oController(TradeO2oOrderMapper orderMapper, TradeGrouponVoucherMapper voucherMapper,
                         JdbcTemplate jdbc, IdGen idGen) {
        this.orderMapper = orderMapper;
        this.voucherMapper = voucherMapper;
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    @GetMapping("/orders/page")
    @RequirePerm("o2o:order:list")
    public Result<Map<String, Object>> orders(@RequestParam(required = false) Integer status,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "20") int pageSize) {
        Long sid = Ctx.currentStoreId();
        StringBuilder where = new StringBuilder(" WHERE tenant_id = ?");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId()));
        if (sid != null && sid > 0) {
            where.append(" AND store_id = ?");
            args.add(sid);
        }
        if (status != null && status >= 0) {
            where.append(" AND order_status = ?");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (platform_order_no LIKE ? OR receiver_name LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM trade_o2o_order" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        return Result.ok(Map.of("total", total, "records", jdbc.queryForList(
                "SELECT * FROM trade_o2o_order" + where + " ORDER BY id DESC LIMIT ? OFFSET ?", args.toArray())));
    }

    @PostMapping("/orders/{id}/{action}")
    @RequirePerm("o2o:order:accept")
    public Result<Void> action(@PathVariable Long id, @PathVariable String action,
                               @RequestBody(required = false) Map<String, Object> body) {
        TradeO2oOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BizException("外卖订单不存在");
        }
        if ("accept".equals(action)) {
            if (order.getOrderStatus() != 0) {
                throw new BizException("仅待接单订单可接单");
            }
            order.setOrderStatus(1);
            order.setAcceptAt(LocalDateTime.now());
        } else if ("reject".equals(action)) {
            order.setOrderStatus(5);
            order.setCancelReason(body == null ? "" : String.valueOf(body.getOrDefault("reason", "")));
        } else if ("finish".equals(action)) {
            order.setOrderStatus(4);
            order.setFinishAt(LocalDateTime.now());
        } else {
            throw new BizException("未知操作");
        }
        orderMapper.updateById(order);
        return Result.ok();
    }

    @GetMapping("/groupon/page")
    @RequirePerm("trade:groupon:verify")
    public Result<Map<String, Object>> groupon(@RequestParam(required = false) Integer status,
                                               @RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "20") int pageSize) {
        Long sid = Ctx.currentStoreId();
        StringBuilder where = new StringBuilder(" WHERE tenant_id = ?");
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId()));
        if (sid != null && sid > 0) {
            where.append(" AND store_id = ?");
            args.add(sid);
        }
        if (status != null && status >= 0) {
            where.append(" AND status = ?");
            args.add(status);
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM trade_groupon_voucher" + where,
                Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        return Result.ok(Map.of("total", total, "records", jdbc.queryForList(
                "SELECT * FROM trade_groupon_voucher" + where + " ORDER BY id DESC LIMIT ? OFFSET ?",
                args.toArray())));
    }

    @PostMapping("/groupon/verify")
    @RequirePerm("trade:groupon:verify")
    public Result<Map<String, Object>> verify(@RequestBody Map<String, Object> body) {
        String code = String.valueOf(body.get("voucherCode"));
        if (code.isBlank()) {
            throw new BizException("请输入券码");
        }
        TradeGrouponVoucher voucher = voucherMapper.selectOne(new LambdaQueryWrapper<TradeGrouponVoucher>()
                .eq(TradeGrouponVoucher::getVoucherCode, code).last("LIMIT 1"));
        if (voucher == null) {
            voucher = new TradeGrouponVoucher();
            voucher.setId(idGen.next());
            voucher.setTenantId(Ctx.tenantId());
            voucher.setStoreId(Ctx.currentStoreId());
            voucher.setBusinessDate(LocalDate.now());
            voucher.setPlatform(String.valueOf(body.getOrDefault("platform", "MEITUAN")));
            voucher.setVoucherCode(code);
            voucher.setVoucherName(String.valueOf(body.getOrDefault("voucherName", "团购券")));
            voucher.setFaceAmount(new BigDecimal(String.valueOf(body.getOrDefault("faceAmount", "0"))));
            voucher.setVerifyAmount(new BigDecimal(String.valueOf(body.getOrDefault("faceAmount", "0"))));
            voucher.setStatus(1);
            voucher.setVerifyAt(LocalDateTime.now());
            voucher.setVerifyBy(Ctx.userId());
            voucher.setReconcileStatus(0);
            voucher.setCreatedAt(LocalDateTime.now());
            voucherMapper.insert(voucher);
        } else {
            if (voucher.getStatus() != 0) {
                throw new BizException("该券码已核销或不可用");
            }
            voucher.setStatus(1);
            voucher.setVerifyAmount(voucher.getFaceAmount());
            voucher.setVerifyAt(LocalDateTime.now());
            voucher.setVerifyBy(Ctx.userId());
            voucherMapper.updateById(voucher);
        }
        return Result.ok(Map.of("voucherId", voucher.getId(), "status", voucher.getStatus(),
                "amount", voucher.getVerifyAmount()));
    }

    @PostMapping("/groupon/{id}/reverse")
    @RequirePerm("trade:groupon:verify")
    public Result<Void> reverse(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        TradeGrouponVoucher voucher = voucherMapper.selectById(id);
        if (voucher == null || voucher.getStatus() != 1) {
            throw new BizException("仅已核销券可撤销");
        }
        voucher.setStatus(2);
        voucher.setReverseAt(LocalDateTime.now());
        voucher.setReverseReason(body == null ? "" : String.valueOf(body.getOrDefault("reason", "")));
        voucherMapper.updateById(voucher);
        return Result.ok();
    }
}

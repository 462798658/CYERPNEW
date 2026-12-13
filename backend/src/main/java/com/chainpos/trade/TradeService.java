package com.chainpos.trade;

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
public class TradeService {
    private final BizTableMapper tableMapper;
    private final BizTableSessionMapper sessionMapper;
    private final BizAreaMapper areaMapper;
    private final TradeOrderMapper orderMapper;
    private final TradeOrderItemMapper itemMapper;
    private final TradePaymentMapper paymentMapper;
    private final TradeRefundMapper refundMapper;
    private final TradeShiftMapper shiftMapper;
    private final TradeShiftPaymentMapper shiftPaymentMapper;
    private final TradeSensitiveLogMapper sensitiveMapper;
    private final TradePrintTaskMapper printMapper;
    private final FinDayCloseMapper dayCloseMapper;
    private final RptStoreDailyMapper storeDailyMapper;
    private final MemMemberMapper memberMapper;
    private final MemWalletTxnMapper walletMapper;
    private final MemPointTxnMapper pointMapper;
    private final MemCouponMapper couponMapper;
    private final ProdDishMapper dishMapper;
    private final ProdStoreDishMapper storeDishMapper;
    private final InvDishRecipeMapper recipeMapper;
    private final InvStockMapper stockMapper;
    private final InvStockTxnMapper stockTxnMapper;
    private final CorpAccountMapper corpMapper;
    private final TradeCreditBillMapper creditBillMapper;
    private final JdbcTemplate jdbc;
    private final IdGen idGen;
    private final BizNoGenerator noGen;

    public TradeService(BizTableMapper tableMapper, BizTableSessionMapper sessionMapper,
                        BizAreaMapper areaMapper, TradeOrderMapper orderMapper,
                        TradeOrderItemMapper itemMapper, TradePaymentMapper paymentMapper,
                        TradeRefundMapper refundMapper, TradeShiftMapper shiftMapper,
                        TradeShiftPaymentMapper shiftPaymentMapper, TradeSensitiveLogMapper sensitiveMapper,
                        TradePrintTaskMapper printMapper, FinDayCloseMapper dayCloseMapper,
                        RptStoreDailyMapper storeDailyMapper, MemMemberMapper memberMapper,
                        MemWalletTxnMapper walletMapper, MemPointTxnMapper pointMapper,
                        MemCouponMapper couponMapper, ProdDishMapper dishMapper,
                        ProdStoreDishMapper storeDishMapper, InvDishRecipeMapper recipeMapper,
                        InvStockMapper stockMapper, InvStockTxnMapper stockTxnMapper,
                        CorpAccountMapper corpMapper, TradeCreditBillMapper creditBillMapper,
                        JdbcTemplate jdbc, IdGen idGen, BizNoGenerator noGen) {
        this.tableMapper = tableMapper;
        this.sessionMapper = sessionMapper;
        this.areaMapper = areaMapper;
        this.orderMapper = orderMapper;
        this.itemMapper = itemMapper;
        this.paymentMapper = paymentMapper;
        this.refundMapper = refundMapper;
        this.shiftMapper = shiftMapper;
        this.shiftPaymentMapper = shiftPaymentMapper;
        this.sensitiveMapper = sensitiveMapper;
        this.printMapper = printMapper;
        this.dayCloseMapper = dayCloseMapper;
        this.storeDailyMapper = storeDailyMapper;
        this.memberMapper = memberMapper;
        this.walletMapper = walletMapper;
        this.pointMapper = pointMapper;
        this.couponMapper = couponMapper;
        this.dishMapper = dishMapper;
        this.storeDishMapper = storeDishMapper;
        this.recipeMapper = recipeMapper;
        this.stockMapper = stockMapper;
        this.stockTxnMapper = stockTxnMapper;
        this.corpMapper = corpMapper;
        this.creditBillMapper = creditBillMapper;
        this.jdbc = jdbc;
        this.idGen = idGen;
        this.noGen = noGen;
    }

    // ---------------- 桌台 ----------------
    public List<Map<String, Object>> tableBoard(Long storeId) {
        Long sid = resolveStore(storeId);
        List<BizArea> areas = areaMapper.selectList(new LambdaQueryWrapper<BizArea>()
                .eq(BizArea::getStoreId, sid).eq(BizArea::getStatus, 1).orderByAsc(BizArea::getSort));
        List<BizTable> tables = tableMapper.selectList(new LambdaQueryWrapper<BizTable>()
                .eq(BizTable::getStoreId, sid).orderByAsc(BizTable::getSort));
        List<BizTableSession> sessions = sessionMapper.selectList(new LambdaQueryWrapper<BizTableSession>()
                .eq(BizTableSession::getStoreId, sid)
                .in(BizTableSession::getStatus, 1, 2, 3)
                .orderByDesc(BizTableSession::getId));
        Map<Long, BizTableSession> byTable = new HashMap<>();
        for (BizTableSession s : sessions) {
            byTable.putIfAbsent(s.getTableId(), s);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (BizArea area : areas) {
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("id", area.getId());
            a.put("areaName", area.getAreaName());
            a.put("areaType", area.getAreaType());
            List<Map<String, Object>> ts = new ArrayList<>();
            for (BizTable t : tables) {
                if (!Objects.equals(t.getAreaId(), area.getId())) {
                    continue;
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", t.getId());
                m.put("tableName", t.getTableName());
                m.put("tableCode", t.getTableCode());
                m.put("seatCount", t.getSeatCount());
                m.put("tableType", t.getTableType());
                m.put("status", t.getStatus());
                m.put("minCharge", t.getMinCharge());
                BizTableSession s = byTable.get(t.getId());
                if (s != null) {
                    m.put("sessionId", s.getId());
                    m.put("sessionStatus", s.getStatus());
                    m.put("guestCount", s.getGuestCount());
                    m.put("totalAmount", s.getTotalAmount());
                    m.put("orderId", s.getOrderId());
                    m.put("openAt", s.getOpenAt());
                }
                ts.add(m);
            }
            a.put("tables", ts);
            out.add(a);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> openTable(Long tableId, Map<String, Object> body) {
        BizTable table = tableMapper.selectById(tableId);
        if (table == null) {
            throw new BizException("桌台不存在");
        }
        if (!Ctx.hasStore(table.getStoreId())) {
            throw new BizException(403, "无权操作该门店");
        }
        BizTableSession active = sessionMapper.selectOne(new LambdaQueryWrapper<BizTableSession>()
                .eq(BizTableSession::getTableId, tableId)
                .in(BizTableSession::getStatus, 1, 2, 3).last("LIMIT 1"));
        if (active != null) {
            throw new BizException("桌台已被占用");
        }
        BizTableSession s = new BizTableSession();
        s.setId(idGen.next());
        s.setStoreId(table.getStoreId());
        s.setTableId(tableId);
        s.setSessionNo("T" + System.currentTimeMillis());
        s.setBusinessDate(businessDate(table.getStoreId()));
        s.setStatus(2);
        s.setGuestCount(intOf(body.get("guestCount"), 1));
        s.setMemberId(longOf(body.get("memberId")));
        s.setOrderCount(0);
        s.setTotalAmount(BigDecimal.ZERO);
        s.setPaidAmount(BigDecimal.ZERO);
        s.setDepositAmount(BigDecimal.ZERO);
        s.setOpenAt(LocalDateTime.now());
        s.setOpenBy(Ctx.userId());
        s.setWaiterUserId(longOf(body.get("waiterUserId")));
        s.setSource(1);
        s.setRemark(str(body.get("remark")));
        sessionMapper.insert(s);
        table.setStatus(2);
        tableMapper.updateById(table);
        return Map.of("sessionId", s.getId(), "guestCount", s.getGuestCount());
    }

    public List<Map<String, Object>> activeSessions(Long storeId) {
        Long sid = resolveStore(storeId);
        return jdbc.queryForList("""
                SELECT s.id, s.session_no AS `sessionNo`, s.table_id AS `tableId`, t.table_name AS `tableName`,
                       s.guest_count AS `guestCount`, s.total_amount AS `totalAmount`, s.status, s.open_at AS `openAt`,
                       s.order_id AS `orderId`
                FROM biz_table_session s LEFT JOIN biz_table t ON t.id = s.table_id
                WHERE s.store_id = ? AND s.status IN (1,2,3) ORDER BY s.open_at DESC
                """, sid);
    }

    public Map<String, Object> storeMenu(Long storeId) {
        Long sid = resolveStore(storeId);
        List<Map<String, Object>> categories = jdbc.queryForList("""
                SELECT id, category_name AS name, category_type AS category_type
                FROM prod_category WHERE tenant_id = ? AND status = 1 ORDER BY sort, id
                """, Ctx.tenantId());
        List<Map<String, Object>> dishes = jdbc.queryForList("""
                SELECT d.id, d.dish_name AS name, d.dish_code AS dish_code, d.sale_price AS price,
                       d.member_price AS member_price, d.category_id AS category_id, d.dish_type AS dish_type,
                       d.sold_out AS sold_out, sd.sale_price AS store_price, sd.sold_out AS store_sold_out
                FROM prod_store_dish sd JOIN prod_dish d ON d.id = sd.dish_id
                WHERE sd.store_id = ? AND sd.sale_status = 1 AND d.status = 1
                ORDER BY d.sort, d.id
                """, sid);
        return Map.of("categories", categories, "dishes", dishes);
    }

    // ---------------- 订单 ----------------
    @Transactional
    public Map<String, Object> createOrder(Map<String, Object> body) {
        Long storeId = resolveStore(longOf(body.get("storeId")));
        Long sessionId = longOf(body.get("tableSessionId"));
        BizTableSession session = sessionId > 0 ? sessionMapper.selectById(sessionId) : null;
        Long tableId = longOf(body.get("tableId"));
        if (session != null) {
            tableId = session.getTableId();
        }
        TradeOrder order = new TradeOrder();
        order.setId(idGen.next());
        order.setTenantId(Ctx.tenantId());
        order.setStoreId(storeId);
        order.setBusinessDate(businessDate(storeId));
        order.setOrderNo(noGen.orderNo(storeId));
        order.setOrderType(intOf(body.get("orderType"), 1));
        order.setChannel(intOf(body.get("channel"), 1));
        order.setTableSessionId(sessionId);
        order.setTableId(tableId);
        if (tableId > 0) {
            BizTable t = tableMapper.selectById(tableId);
            order.setTableName(t == null ? "" : t.getTableName());
        }
        order.setQueueNo(str(body.get("queueNo")));
        order.setMemberId(longOf(body.get("memberId")));
        MemberInfo member = loadMember(order.getMemberId());
        order.setMemberCardNo(member.cardNo);
        order.setGuestCount(intOf(body.get("guestCount"), session == null ? 1 : session.getGuestCount()));
        order.setStatus(1);
        order.setOriginalAmount(BigDecimal.ZERO);
        order.setPaidAmount(BigDecimal.ZERO);
        order.setRemark(str(body.get("remark")));
        order.setCashierId(Ctx.userId());
        order.setShiftId(currentShiftId(storeId));
        order.setCreatedBy(Ctx.userId());
        order.setCreatedAt(LocalDateTime.now());
        appendAmounts(order, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        orderMapper.insert(order);
        List<?> items = body.get("items") instanceof List<?> l ? l : List.of();
        for (Object o : items) {
            if (o instanceof Map<?, ?> m) {
                addItem(order, m, member);
            }
        }
        recalcOrder(order);
        orderMapper.updateById(order);
        syncSession(order, session);
        return orderView(order.getId());
    }

    @Transactional
    public Map<String, Object> bindMember(Long orderId, Long memberId) {
        TradeOrder order = mustOrder(orderId);
        if (order.getStatus() == 4 || order.getStatus() == 5) {
            throw new BizException("订单已结账");
        }
        MemberInfo m = loadMember(memberId);
        order.setMemberId(memberId == null ? 0L : memberId);
        order.setMemberCardNo(m.cardNo);
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        return orderView(orderId);
    }

    @SuppressWarnings("unchecked")
    @Transactional
    public Map<String, Object> addItems(Long orderId, Map<String, Object> body) {
        TradeOrder order = mustOrder(orderId);
        if (order.getStatus() == 4 || order.getStatus() == 5 || order.getStatus() == 7 || order.getStatus() == 8) {
            throw new BizException("订单已结账，不能加菜");
        }
        MemberInfo member = loadMember(order.getMemberId());
        List<?> items = body.get("items") instanceof List<?> l ? l : List.of();
        for (Object o : items) {
            if (o instanceof Map<?, ?> m) {
                addItem(order, m, member);
            }
        }
        recalcOrder(order);
        orderMapper.updateById(order);
        BizTableSession session = order.getTableSessionId() > 0
                ? sessionMapper.selectById(order.getTableSessionId()) : null;
        syncSession(order, session);
        return orderView(orderId);
    }

    private void addItem(TradeOrder order, Map<?, ?> m, MemberInfo member) {
        Long dishId = longOf(m.get("dishId"));
        BigDecimal qty = dec(m.get("qty"), BigDecimal.ONE);
        if (dishId == 0 || qty.signum() <= 0) {
            return;
        }
        ProdDish dish = dishMapper.selectById(dishId);
        if (dish == null) {
            throw new BizException("菜品不存在：" + dishId);
        }
        if (dish.getSoldOut() != null && dish.getSoldOut() == 1) {
            throw new BizException(dish.getDishName() + " 已估清");
        }
        ProdStoreDish sd = storeDishMapper.selectOne(new LambdaQueryWrapper<ProdStoreDish>()
                .eq(ProdStoreDish::getStoreId, order.getStoreId())
                .eq(ProdStoreDish::getDishId, dishId).last("LIMIT 1"));
        if (sd != null && (sd.getSaleStatus() != null && sd.getSaleStatus() == 0)) {
            throw new BizException(dish.getDishName() + " 在本店已下架");
        }
        if (sd != null && sd.getSoldOut() != null && sd.getSoldOut() == 1) {
            throw new BizException(dish.getDishName() + " 已估清");
        }
        BigDecimal price = dish.getSalePrice() == null ? BigDecimal.ZERO : dish.getSalePrice();
        if (sd != null && sd.getSalePrice() != null && sd.getSalePrice().signum() > 0) {
            price = sd.getSalePrice();
        }
        if (member.id != null && dish.getMemberPrice() != null && dish.getMemberPrice().signum() > 0
                && (dish.getAllowMemberPrice() == null || dish.getAllowMemberPrice() == 1)) {
            price = dish.getMemberPrice();
        }
        BigDecimal amount = price.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        TradeOrderItem item = new TradeOrderItem();
        item.setId(idGen.next());
        item.setTenantId(order.getTenantId());
        item.setStoreId(order.getStoreId());
        item.setOrderId(order.getId());
        item.setBusinessDate(order.getBusinessDate());
        item.setItemNo(nextItemNo(order.getId()));
        item.setDishId(dishId);
        item.setDishCode(dish.getDishCode());
        item.setDishName(dish.getDishName());
        item.setCategoryId(dish.getCategoryId());
        item.setFinanceCategoryId(dish.getFinanceCategoryId());
        item.setUnitName("");
        item.setSpecName(str(m.get("specName")));
        item.setFlavorText(str(m.get("flavorText")));
        item.setQty(qty);
        item.setOriginalPrice(price);
        item.setSalePrice(price);
        item.setOriginalAmount(amount);
        item.setDiscountAmount(BigDecimal.ZERO);
        item.setNetAmount(amount);
        item.setPackFee(BigDecimal.ZERO);
        item.setCostPrice(dish.getCostPrice() == null ? BigDecimal.ZERO : dish.getCostPrice());
        item.setCostAmount(item.getCostPrice().multiply(qty).setScale(2, RoundingMode.HALF_UP));
        item.setStatus(0);
        item.setKitchenStatus(0);
        item.setReturnQty(BigDecimal.ZERO);
        item.setReturnAmount(BigDecimal.ZERO);
        item.setIsGift(0);
        item.setRemark(str(m.get("remark")));
        item.setSort(item.getItemNo());
        item.setCreatedAt(LocalDateTime.now());
        itemMapper.insert(item);
    }

    private int nextItemNo(Long orderId) {
        Long c = jdbc.queryForObject("SELECT COUNT(*) FROM trade_order_item WHERE order_id = ?", Long.class, orderId);
        return (c == null ? 0 : c.intValue()) + 1;
    }

    private void recalcOrder(TradeOrder order) {
        List<TradeOrderItem> items = itemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, order.getId()));
        BigDecimal original = BigDecimal.ZERO;
        BigDecimal cost = BigDecimal.ZERO;
        for (TradeOrderItem i : items) {
            BigDecimal net = i.getNetAmount() == null ? BigDecimal.ZERO : i.getNetAmount();
            original = original.add(net);
            cost = cost.add(i.getCostAmount() == null ? BigDecimal.ZERO : i.getCostAmount());
        }
        order.setOriginalAmount(original.setScale(2, RoundingMode.HALF_UP));
        order.setCostAmount(cost.setScale(2, RoundingMode.HALF_UP));
        BigDecimal payable = original
                .subtract(nz(order.getDiscountAmount()))
                .add(nz(order.getServiceCharge()))
                .add(nz(order.getPackFee()))
                .subtract(nz(order.getRoundOff()));
        if (payable.signum() < 0) {
            payable = BigDecimal.ZERO;
        }
        order.setPayableAmount(payable.setScale(2, RoundingMode.HALF_UP));
        order.setGrossProfit(order.getPayableAmount().subtract(cost));
        order.setUpdatedAt(LocalDateTime.now());
    }

    private void syncSession(TradeOrder order, BizTableSession session) {
        if (session == null) {
            return;
        }
        session.setOrderId(order.getId());
        session.setOrderCount((session.getOrderCount() == null ? 0 : session.getOrderCount()) + 1);
        session.setTotalAmount(order.getPayableAmount());
        if (session.getStatus() == 1) {
            session.setStatus(2);
        }
        sessionMapper.updateById(session);
        BizTable table = tableMapper.selectById(session.getTableId());
        if (table != null && (table.getStatus() == null || table.getStatus() == 1)) {
            table.setStatus(2);
            tableMapper.updateById(table);
        }
    }

    @SuppressWarnings("unchecked")
    @Transactional
    public Map<String, Object> checkout(Long orderId, Map<String, Object> body) {
        TradeOrder order = mustOrder(orderId);
        if (order.getStatus() == 4 || order.getStatus() == 5) {
            return orderView(orderId);
        }
        if (order.getStatus() == 7 || order.getStatus() == 8 || order.getStatus() == 6) {
            throw new BizException("订单状态不允许结账");
        }
        recalcOrder(order);
        BigDecimal payable = order.getPayableAmount();
        // 优惠券
        Long couponId = longOf(body.get("couponId"));
        if (couponId > 0) {
            MemCoupon coupon = couponMapper.selectById(couponId);
            if (coupon == null || coupon.getStatus() == null || coupon.getStatus() != 0) {
                throw new BizException("优惠券不可用");
            }
            if (coupon.getValidEnd() != null && coupon.getValidEnd().isBefore(LocalDateTime.now())) {
                throw new BizException("优惠券已过期");
            }
            BigDecimal face = coupon.getFaceValue() == null ? BigDecimal.ZERO : coupon.getFaceValue();
            if (coupon.getThresholdAmount() != null && order.getOriginalAmount().compareTo(coupon.getThresholdAmount()) < 0) {
                throw new BizException("未达到优惠券使用门槛");
            }
            if (face.compareTo(payable) > 0) {
                face = payable;
            }
            order.setCouponDiscountAmount(face);
            payable = payable.subtract(face).max(BigDecimal.ZERO);
            coupon.setStatus(1);
            coupon.setUsedAt(LocalDateTime.now());
            coupon.setUsedOrderId(order.getId());
            coupon.setUsedStoreId(order.getStoreId());
            couponMapper.updateById(coupon);
        }
        BigDecimal roundOff = dec(body.get("roundOff"), BigDecimal.ZERO);
        if (roundOff.signum() > 0) {
            order.setRoundOff(roundOff);
            payable = payable.subtract(roundOff).max(BigDecimal.ZERO);
        }
        order.setDiscountAmount(nz(order.getDishDiscountAmount()).add(nz(order.getPromoDiscountAmount()))
                .add(nz(order.getCouponDiscountAmount())).add(nz(order.getMemberDiscountAmount()))
                .add(nz(order.getOtherDiscountAmount())));
        order.setPayableAmount(payable.setScale(2, RoundingMode.HALF_UP));

        List<Map<String, Object>> payments = body.get("payments") instanceof List<?> l
                ? (List<Map<String, Object>>) l : List.of();
        BigDecimal paid = BigDecimal.ZERO;
        Long shiftId = currentShiftId(order.getStoreId());
        for (Map<String, Object> p : payments) {
            BigDecimal amount = dec(p.get("amount"), BigDecimal.ZERO);
            if (amount.signum() <= 0) {
                continue;
            }
            int payType = intOf(p.get("payType"), 8);
            if (payType == 5) {
                MemberInfo member = loadMember(order.getMemberId());
                if (member.id == null) {
                    throw new BizException("会员储值支付需关联会员");
                }
                MemMember mm = memberMapper.selectById(member.id);
                BigDecimal balance = nz(mm.getBalance());
                if (balance.compareTo(amount) < 0) {
                    throw new BizException("会员余额不足");
                }
                BigDecimal before = balance;
                mm.setBalance(balance.subtract(amount));
                mm.setUpdatedAt(LocalDateTime.now());
                memberMapper.updateById(mm);
                MemWalletTxn txn = new MemWalletTxn();
                txn.setId(idGen.next());
                txn.setTenantId(order.getTenantId());
                txn.setStoreId(order.getStoreId());
                txn.setMemberId(mm.getId());
                txn.setTxnNo(noGen.txnNo("W"));
                txn.setTxnType(3);
                txn.setAmount(amount.negate());
                txn.setPrincipalAmount(amount.negate());
                txn.setGiftAmount(BigDecimal.ZERO);
                txn.setBalanceBefore(before);
                txn.setBalanceAfter(mm.getBalance());
                txn.setOrderId(order.getId());
                txn.setOperatorId(Ctx.userId());
                txn.setRemark("会员余额结账");
                txn.setCreatedAt(LocalDateTime.now());
                walletMapper.insert(txn);
            }
            TradePayment pay = new TradePayment();
            pay.setId(idGen.next());
            pay.setTenantId(order.getTenantId());
            pay.setStoreId(order.getStoreId());
            pay.setBusinessDate(order.getBusinessDate());
            pay.setPayNo(noGen.payNo());
            pay.setOrderId(order.getId());
            pay.setMethodCode(str(p.getOrDefault("methodCode", defaultMethod(payType))));
            pay.setPayType(payType);
            pay.setAmount(amount);
            pay.setReceivedAmount(dec(p.get("receivedAmount"), amount));
            pay.setChangeAmount(dec(p.get("changeAmount"), BigDecimal.ZERO));
            pay.setChannelTradeNo(str(p.get("channelTradeNo")));
            pay.setStatus(1);
            pay.setCashierId(Ctx.userId());
            pay.setShiftId(shiftId);
            pay.setPaidAt(LocalDateTime.now());
            pay.setCreatedAt(LocalDateTime.now());
            paymentMapper.insert(pay);
            paid = paid.add(amount);
        }
        BigDecimal credit = BigDecimal.ZERO;
        Long corpId = longOf(body.get("corpId"));
        if (corpId > 0) {
            credit = payable.subtract(paid).max(BigDecimal.ZERO);
            if (credit.signum() > 0) {
                CorpAccount corp = corpMapper.selectById(corpId);
                if (corp == null || corp.getStatus() == null || corp.getStatus() != 1) {
                    throw new BizException("挂账企业不可用");
                }
                if (nz(corp.getCreditLimit()).signum() > 0
                        && nz(corp.getCreditUsed()).add(credit).compareTo(corp.getCreditLimit()) > 0) {
                    throw new BizException("超出企业授信额度");
                }
                corp.setCreditUsed(nz(corp.getCreditUsed()).add(credit));
                corpMapper.updateById(corp);
                TradeCreditBill bill = new TradeCreditBill();
                bill.setId(idGen.next());
                bill.setTenantId(order.getTenantId());
                bill.setStoreId(order.getStoreId());
                bill.setBusinessDate(order.getBusinessDate());
                bill.setBillNo(noGen.billNo("K"));
                bill.setOrderId(order.getId());
                bill.setCorpId(corpId);
                bill.setSignerName(str(body.get("signerName")));
                bill.setAmount(credit);
                bill.setSettledAmount(BigDecimal.ZERO);
                bill.setStatus(0);
                bill.setBillAt(LocalDateTime.now());
                bill.setDueDate(order.getBusinessDate().plusDays(corp.getSettleCycle() == null ? 30 : corp.getSettleCycle() * 15L));
                bill.setRemark(str(body.get("remark")));
                bill.setCreatedAt(LocalDateTime.now());
                creditBillMapper.insert(bill);
            }
        }
        BigDecimal totalSettle = paid.add(credit);
        if (totalSettle.compareTo(payable) < 0) {
            throw new BizException("支付金额不足，应收 " + payable + "，已收 " + totalSettle);
        }
        if (totalSettle.subtract(payable).compareTo(new BigDecimal("0.01")) > 0) {
            throw new BizException("支付金额超出应收，请检查找零");
        }
        order.setPaidAmount(paid);
        order.setCreditAmount(credit);
        order.setCheckoutAt(LocalDateTime.now());
        order.setCheckoutType(credit.signum() > 0 ? 2 : 1);
        order.setStatus(credit.signum() > 0 ? 5 : 4);
        order.setSettlementStatus(0);
        order.setShiftId(shiftId);
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);

        // 台位释放
        if (order.getTableSessionId() != null && order.getTableSessionId() > 0) {
            BizTableSession session = sessionMapper.selectById(order.getTableSessionId());
            if (session != null) {
                session.setStatus(5);
                session.setPaidAmount(paid);
                session.setTotalAmount(payable);
                session.setCheckoutAt(LocalDateTime.now());
                session.setClearAt(LocalDateTime.now());
                sessionMapper.updateById(session);
                BizTable table = tableMapper.selectById(session.getTableId());
                if (table != null) {
                    table.setStatus(1);
                    tableMapper.updateById(table);
                }
            }
        }
        // 会员积分
        if (order.getMemberId() != null && order.getMemberId() > 0 && payable.signum() > 0) {
            MemMember member = memberMapper.selectById(order.getMemberId());
            if (member != null && member.getStatus() != null && member.getStatus() == 1) {
                long points = payable.setScale(0, RoundingMode.DOWN).longValue();
                if (points > 0) {
                    long before = member.getPoints() == null ? 0L : member.getPoints();
                    member.setPoints(before + points);
                    member.setTotalConsume(nz(member.getTotalConsume()).add(payable));
                    member.setConsumeCount((member.getConsumeCount() == null ? 0 : member.getConsumeCount()) + 1);
                    member.setLastConsumeAt(LocalDateTime.now());
                    memberMapper.updateById(member);
                    MemPointTxn pt = new MemPointTxn();
                    pt.setId(idGen.next());
                    pt.setTenantId(order.getTenantId());
                    pt.setStoreId(order.getStoreId());
                    pt.setMemberId(member.getId());
                    pt.setTxnNo(noGen.txnNo("PT"));
                    pt.setTxnType(1);
                    pt.setPoints(points);
                    pt.setPointsBefore(before);
                    pt.setPointsAfter(before + points);
                    pt.setOrderId(order.getId());
                    pt.setOperatorId(Ctx.userId());
                    pt.setRemark("消费获得积分");
                    pt.setCreatedAt(LocalDateTime.now());
                    pointMapper.insert(pt);
                }
            }
        }
        deductStock(order);
        TradePrintTask print = new TradePrintTask();
        print.setId(idGen.next());
        print.setTenantId(order.getTenantId());
        print.setStoreId(order.getStoreId());
        print.setTaskNo(noGen.billNo("PR"));
        print.setTaskType(1);
        print.setOrderId(order.getId());
        print.setStation("前台");
        print.setContent("订单 " + order.getOrderNo() + " 应收 " + order.getPayableAmount());
        print.setCopies(1);
        print.setStatus(0);
        print.setOperatorId(Ctx.userId());
        print.setCreatedAt(LocalDateTime.now());
        printMapper.insert(print);
        return orderView(orderId);
    }

    private void deductStock(TradeOrder order) {
        List<TradeOrderItem> items = itemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, order.getId()));
        for (TradeOrderItem item : items) {
            List<InvDishRecipe> recipes = recipeMapper.selectList(new LambdaQueryWrapper<InvDishRecipe>()
                    .eq(InvDishRecipe::getDishId, item.getDishId())
                    .eq(InvDishRecipe::getStatus, 1));
            for (InvDishRecipe r : recipes) {
                BigDecimal need = item.getQty().subtract(nz(item.getReturnQty())).multiply(nz(r.getQty()))
                        .multiply(BigDecimal.ONE.add(nz(r.getLossRate()))).setScale(3, RoundingMode.HALF_UP);
                InvStock stock = stockMapper.selectOne(new LambdaQueryWrapper<InvStock>()
                        .eq(InvStock::getStoreId, order.getStoreId())
                        .eq(InvStock::getMaterialId, r.getMaterialId())
                        .last("LIMIT 1"));
                if (stock == null) {
                    continue;
                }
                BigDecimal before = nz(stock.getQty());
                stock.setQty(before.subtract(need));
                stock.setAmount(nz(stock.getQty()).multiply(nz(stock.getCostPrice())).setScale(2, RoundingMode.HALF_UP));
                stock.setLastOutAt(LocalDateTime.now());
                stockMapper.updateById(stock);
                InvStockTxn txn = new InvStockTxn();
                txn.setId(idGen.next());
                txn.setTenantId(order.getTenantId());
                txn.setStoreId(order.getStoreId());
                txn.setWarehouseId(stock.getWarehouseId());
                txn.setMaterialId(stock.getMaterialId());
                txn.setTxnNo(noGen.txnNo("ST"));
                txn.setTxnType(2);
                txn.setBizType("ORDER");
                txn.setBizId(order.getId());
                txn.setBizNo(order.getOrderNo());
                txn.setDirection(2);
                txn.setQty(need.negate());
                txn.setCostPrice(stock.getCostPrice());
                txn.setAmount(need.multiply(nz(stock.getCostPrice())).setScale(2, RoundingMode.HALF_UP).negate());
                txn.setQtyBefore(before);
                txn.setQtyAfter(stock.getQty());
                txn.setOperatorId(Ctx.userId());
                txn.setRemark("点餐消耗");
                txn.setCreatedAt(LocalDateTime.now());
                stockTxnMapper.insert(txn);
            }
        }
    }

    @Transactional
    public Map<String, Object> returnDish(Long orderId, Map<String, Object> body) {
        TradeOrder order = mustOrder(orderId);
        if (order.getStatus() == 4 || order.getStatus() == 5) {
            throw new BizException("已结账订单请走退款流程");
        }
        Long itemId = longOf(body.get("itemId"));
        TradeOrderItem item = itemMapper.selectById(itemId);
        if (item == null || !Objects.equals(item.getOrderId(), orderId)) {
            throw new BizException("明细不存在");
        }
        BigDecimal qty = dec(body.get("qty"), item.getQty());
        BigDecimal canReturn = item.getQty().subtract(nz(item.getReturnQty()));
        if (qty.compareTo(canReturn) > 0) {
            throw new BizException("退菜数量超出可退数量");
        }
        BigDecimal amount = item.getSalePrice().multiply(qty).setScale(2, RoundingMode.HALF_UP);
        item.setReturnQty(nz(item.getReturnQty()).add(qty));
        item.setReturnAmount(nz(item.getReturnAmount()).add(amount));
        if (item.getReturnQty().compareTo(item.getQty()) >= 0) {
            item.setStatus(1);
            item.setKitchenStatus(4);
        }
        item.setNetAmount(item.getNetAmount().subtract(amount).max(BigDecimal.ZERO));
        itemMapper.updateById(item);
        recalcOrder(order);
        orderMapper.updateById(order);
        BizTableSession session = order.getTableSessionId() > 0
                ? sessionMapper.selectById(order.getTableSessionId()) : null;
        if (session != null) {
            session.setTotalAmount(order.getPayableAmount());
            sessionMapper.updateById(session);
        }
        sensitive(order, 1, itemId, amount, str(body.get("reason")));
        return orderView(orderId);
    }

    @Transactional
    public Map<String, Object> refund(Long orderId, Map<String, Object> body) {
        TradeOrder order = mustOrder(orderId);
        if (order.getStatus() != 4) {
            throw new BizException("仅已结账订单可退款");
        }
        ensureDayOpen(order.getStoreId(), order.getBusinessDate());
        BigDecimal refundable = nz(order.getPaidAmount()).subtract(nz(order.getRefundAmount()));
        BigDecimal amount = dec(body.get("amount"), refundable);
        if (amount.signum() <= 0 || amount.compareTo(refundable) > 0) {
            throw new BizException("退款金额不合法，可退 " + refundable);
        }
        TradeRefund refund = new TradeRefund();
        refund.setId(idGen.next());
        refund.setTenantId(order.getTenantId());
        refund.setStoreId(order.getStoreId());
        refund.setBusinessDate(order.getBusinessDate());
        refund.setRefundNo(noGen.refundNo());
        refund.setOrderId(order.getId());
        refund.setRefundType(amount.compareTo(refundable) == 0 ? 1 : 2);
        refund.setAmount(amount);
        refund.setReason(str(body.get("reason")));
        refund.setStatus(1);
        refund.setApplyBy(Ctx.userId());
        refund.setApproveBy(Ctx.userId());
        refund.setApproveAt(LocalDateTime.now());
        refund.setRefundAt(LocalDateTime.now());
        refund.setCreatedAt(LocalDateTime.now());
        refundMapper.insert(refund);
        order.setRefundAmount(nz(order.getRefundAmount()).add(amount));
        if (order.getRefundAmount().compareTo(nz(order.getPaidAmount())) >= 0) {
            order.setStatus(7);
        }
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        List<TradePayment> pays = paymentMapper.selectList(new LambdaQueryWrapper<TradePayment>()
                .eq(TradePayment::getOrderId, orderId).eq(TradePayment::getStatus, 1));
        for (TradePayment p : pays) {
            p.setStatus(order.getStatus() == 7 ? 3 : 4);
            paymentMapper.updateById(p);
        }
        sensitive(order, 2, refund.getId(), amount, str(body.get("reason")));
        return orderView(orderId);
    }

    @Transactional
    public Map<String, Object> reverse(Long orderId, Map<String, Object> body) {
        TradeOrder order = mustOrder(orderId);
        if (order.getStatus() != 4) {
            throw new BizException("仅已结账订单可反结账");
        }
        if (!Objects.equals(order.getBusinessDate(), LocalDate.now())) {
            throw new BizException("仅可反结账当日订单");
        }
        ensureDayOpen(order.getStoreId(), order.getBusinessDate());
        List<TradePayment> pays = paymentMapper.selectList(new LambdaQueryWrapper<TradePayment>()
                .eq(TradePayment::getOrderId, orderId).eq(TradePayment::getStatus, 1));
        for (TradePayment p : pays) {
            p.setStatus(3);
            paymentMapper.updateById(p);
        }
        order.setStatus(8);
        order.setUpdatedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        sensitive(order, 3, orderId, nz(order.getPaidAmount()), str(body.get("reason")));
        return orderView(orderId);
    }

    private void sensitive(TradeOrder order, int type, Long bizId, BigDecimal amount, String reason) {
        TradeSensitiveLog log = new TradeSensitiveLog();
        log.setId(idGen.next());
        log.setTenantId(order.getTenantId());
        log.setStoreId(order.getStoreId());
        log.setBusinessDate(order.getBusinessDate());
        log.setOperType(type);
        log.setOrderId(order.getId());
        log.setItemId(bizId);
        log.setAmount(amount);
        log.setReason(reason);
        log.setOperatorId(Ctx.userId());
        log.setApproveStatus(1);
        log.setCreatedAt(LocalDateTime.now());
        sensitiveMapper.insert(log);
    }

    public Map<String, Object> orderView(Long orderId) {
        TradeOrder order = mustOrder(orderId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("order", order);
        out.put("items", itemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                .eq(TradeOrderItem::getOrderId, orderId).orderByAsc(TradeOrderItem::getSort)));
        out.put("payments", paymentMapper.selectList(new LambdaQueryWrapper<TradePayment>()
                .eq(TradePayment::getOrderId, orderId).orderByAsc(TradePayment::getId)));
        return out;
    }

    public Map<String, Object> orderPage(String keyword, Integer status, String dateStart, String dateEnd,
                                         Long storeId, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        StringBuilder sql = new StringBuilder("""
                SELECT o.*, s.store_name FROM trade_order o
                LEFT JOIN sys_store s ON s.id = o.store_id
                WHERE o.tenant_id = ? AND o.store_id = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.add(sid);
        if (status != null && status >= 0) {
            sql.append(" AND o.status = ?");
            args.add(status);
        }
        if (dateStart != null && !dateStart.isBlank()) {
            sql.append(" AND o.business_date >= ?");
            args.add(dateStart);
        }
        if (dateEnd != null && !dateEnd.isBlank()) {
            sql.append(" AND o.business_date <= ?");
            args.add(dateEnd);
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (o.order_no LIKE ? OR o.table_name LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM (" + sql + ") t", Long.class, args.toArray());
        sql.append(" ORDER BY o.id DESC LIMIT ? OFFSET ?");
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        return Map.of("total", total, "records", jdbc.queryForList(sql.toString(), args.toArray()));
    }

    // ---------------- 交班 ----------------
    public Map<String, Object> shiftCurrent(Long storeId) {
        Long sid = resolveStore(storeId);
        List<Map<String, Object>> list = jdbc.queryForList("""
                SELECT * FROM trade_shift WHERE store_id = ? AND cashier_id = ? AND status = 0
                ORDER BY id DESC LIMIT 1
                """, sid, Ctx.userId());
        return list.isEmpty() ? null : list.get(0);
    }

    @Transactional
    public Map<String, Object> shiftOpen(Map<String, Object> body) {
        Long sid = resolveStore(longOf(body.get("storeId")));
        Map<String, Object> cur = shiftCurrent(sid);
        if (cur != null) {
            throw new BizException("存在未交班的班次");
        }
        TradeShift shift = new TradeShift();
        shift.setId(idGen.next());
        shift.setTenantId(Ctx.tenantId());
        shift.setStoreId(sid);
        shift.setShiftNo(noGen.shiftNo(sid));
        shift.setBusinessDate(businessDate(sid));
        shift.setShiftName("班次 " + LocalDateTime.now().toLocalTime().withNano(0));
        shift.setCashierId(Ctx.userId());
        shift.setStartAt(LocalDateTime.now());
        shift.setStatus(0);
        shift.setOpeningBalance(dec(body.get("openingBalance"), BigDecimal.ZERO));
        shift.setOrderCount(0);
        shift.setOrderAmount(BigDecimal.ZERO);
        shift.setPaidAmount(BigDecimal.ZERO);
        shift.setRefundAmount(BigDecimal.ZERO);
        shift.setCreditAmount(BigDecimal.ZERO);
        shift.setCreatedAt(LocalDateTime.now());
        shiftMapper.insert(shift);
        return Map.of("shiftId", shift.getId(), "shiftNo", shift.getShiftNo());
    }

    @Transactional
    public Map<String, Object> shiftClose(Long shiftId, Map<String, Object> body) {
        TradeShift shift = shiftMapper.selectById(shiftId);
        if (shift == null) {
            throw new BizException("班次不存在");
        }
        if (shift.getStatus() != 0) {
            throw new BizException("班次已交班");
        }
        List<Map<String, Object>> byPay = jdbc.queryForList("""
                SELECT pay_type, COUNT(*) AS cnt, SUM(amount) AS amt
                FROM trade_payment WHERE store_id = ? AND shift_id = ? AND status = 1
                GROUP BY pay_type
                """, shift.getStoreId(), shiftId);
        BigDecimal cashShould = nz(shift.getOpeningBalance());
        BigDecimal paid = BigDecimal.ZERO;
        int orderCount = 0;
        for (Map<String, Object> p : byPay) {
            int payType = ((Number) p.get("pay_type")).intValue();
            int cnt = ((Number) p.get("cnt")).intValue();
            BigDecimal amt = p.get("amt") == null ? BigDecimal.ZERO : new BigDecimal(String.valueOf(p.get("amt")));
            TradeShiftPayment sp = new TradeShiftPayment();
            sp.setId(idGen.next());
            sp.setTenantId(Ctx.tenantId());
            sp.setShiftId(shiftId);
            sp.setPayType(payType);
            sp.setMethodCode(defaultMethod(payType));
            sp.setPayCount(cnt);
            sp.setPayAmount(amt);
            sp.setRefundCount(0);
            sp.setRefundAmount(BigDecimal.ZERO);
            sp.setNetAmount(amt);
            sp.setCreatedAt(LocalDateTime.now());
            shiftPaymentMapper.insert(sp);
            paid = paid.add(amt);
            if (payType == 1) {
                cashShould = cashShould.add(amt);
            }
        }
        List<Map<String, Object>> orders = jdbc.queryForList("""
                SELECT COUNT(*) AS cnt, COALESCE(SUM(payable_amount),0) AS amt, COALESCE(SUM(credit_amount),0) AS credit,
                       COALESCE(SUM(refund_amount),0) AS refund
                FROM trade_order WHERE store_id = ? AND shift_id = ? AND status IN (4,5,7)
                """, shift.getStoreId(), shiftId);
        if (!orders.isEmpty()) {
            Map<String, Object> o = orders.get(0);
            orderCount = ((Number) o.get("cnt")).intValue();
            shift.setOrderAmount(dec(o.get("amt"), BigDecimal.ZERO));
            shift.setCreditAmount(dec(o.get("credit"), BigDecimal.ZERO));
            shift.setRefundAmount(dec(o.get("refund"), BigDecimal.ZERO));
        }
        BigDecimal cashActual = dec(body.get("cashActual"), BigDecimal.ZERO);
        shift.setEndAt(LocalDateTime.now());
        shift.setStatus(1);
        shift.setOrderCount(orderCount);
        shift.setPaidAmount(paid);
        shift.setCashShould(cashShould);
        shift.setCashActual(cashActual);
        shift.setCashDiff(cashActual.subtract(cashShould));
        shift.setHandoverUserId(Ctx.userId());
        shift.setRemark(str(body.get("remark")));
        shiftMapper.updateById(shift);
        return Map.of("shiftId", shiftId, "cashShould", cashShould, "cashActual", cashActual,
                "cashDiff", shift.getCashDiff());
    }

    public Map<String, Object> shiftPage(Long storeId, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM trade_shift WHERE store_id = ?", Long.class, sid);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.*, u.real_name AS cashier_name FROM trade_shift s
                LEFT JOIN sys_user u ON u.id = s.cashier_id
                WHERE s.store_id = ? ORDER BY s.id DESC LIMIT ? OFFSET ?
                """, sid, pageSize, (pageNum - 1) * pageSize);
        for (Map<String, Object> row : rows) {
            row.put("cashierName", row.get("cashier_name"));
        }
        return Map.of("total", total, "records", rows);
    }

    // ---------------- 日结 ----------------
    @Transactional
    public Map<String, Object> generateDayClose(Map<String, Object> body) {
        Long sid = resolveStore(longOf(body.get("storeId")));
        LocalDate date = body.get("businessDate") == null
                ? LocalDate.now() : LocalDate.parse(String.valueOf(body.get("businessDate")));
        List<Map<String, Object>> agg = jdbc.queryForList("""
                SELECT COUNT(*) AS order_count,
                       SUM(CASE WHEN order_type = 1 THEN 1 ELSE 0 END) AS dine_in,
                       SUM(CASE WHEN order_type = 2 THEN 1 ELSE 0 END) AS takeout,
                       SUM(CASE WHEN order_type = 4 THEN 1 ELSE 0 END) AS groupon,
                       SUM(CASE WHEN order_type = 3 THEN 1 ELSE 0 END) AS retail,
                       COALESCE(SUM(guest_count),0) AS guest_count,
                       COALESCE(SUM(original_amount),0) AS original_amount,
                       COALESCE(SUM(discount_amount),0) AS discount_amount,
                       COALESCE(SUM(service_charge),0) AS service_charge,
                       COALESCE(SUM(round_off),0) AS round_off,
                       COALESCE(SUM(payable_amount),0) AS payable_amount,
                       COALESCE(SUM(paid_amount),0) AS paid_amount,
                       COALESCE(SUM(credit_amount),0) AS credit_amount,
                       COALESCE(SUM(refund_amount),0) AS refund_amount,
                       COALESCE(SUM(cost_amount),0) AS cost_amount,
                       COALESCE(SUM(gross_profit),0) AS gross_profit
                FROM trade_order WHERE store_id = ? AND business_date = ? AND status IN (4,5,7,8)
                """, sid, date);
        Map<String, Object> a = agg.isEmpty() ? Map.of() : agg.get(0);
        BigDecimal paid = dec(a.get("paid_amount"), BigDecimal.ZERO);
        BigDecimal cost = dec(a.get("cost_amount"), BigDecimal.ZERO);
        int orders = a.get("order_count") == null ? 0 : ((Number) a.get("order_count")).intValue();
        FinDayClose close = dayCloseMapper.selectOne(new LambdaQueryWrapper<FinDayClose>()
                .eq(FinDayClose::getStoreId, sid).eq(FinDayClose::getBusinessDate, date).last("LIMIT 1"));
        if (close == null) {
            close = new FinDayClose();
            close.setId(idGen.next());
            close.setTenantId(Ctx.tenantId());
            close.setStoreId(sid);
            close.setBusinessDate(date);
            close.setCloseNo(noGen.closeNo(sid, date));
            close.setCreatedAt(LocalDateTime.now());
        }
        close.setStatus(1);
        close.setOrderCount(orders);
        close.setDineInCount(intOf(a.get("dine_in"), 0));
        close.setTakeoutCount(intOf(a.get("takeout"), 0));
        close.setGrouponCount(intOf(a.get("groupon"), 0));
        close.setRetailCount(intOf(a.get("retail"), 0));
        close.setGuestCount(intOf(a.get("guest_count"), 0));
        close.setOriginalAmount(dec(a.get("original_amount"), BigDecimal.ZERO));
        close.setDiscountAmount(dec(a.get("discount_amount"), BigDecimal.ZERO));
        close.setServiceCharge(dec(a.get("service_charge"), BigDecimal.ZERO));
        close.setRoundOff(dec(a.get("round_off"), BigDecimal.ZERO));
        close.setPayableAmount(dec(a.get("payable_amount"), BigDecimal.ZERO));
        close.setPaidAmount(paid);
        close.setCreditAmount(dec(a.get("credit_amount"), BigDecimal.ZERO));
        close.setRefundAmount(dec(a.get("refund_amount"), BigDecimal.ZERO));
        close.setRefundCount(0);
        close.setCostAmount(cost);
        close.setGrossProfit(paid.subtract(cost));
        close.setGrossRate(paid.signum() == 0 ? BigDecimal.ZERO
                : paid.subtract(cost).divide(paid, 4, RoundingMode.HALF_UP));
        close.setAvgPrice(orders == 0 ? BigDecimal.ZERO : paid.divide(BigDecimal.valueOf(orders), 2, RoundingMode.HALF_UP));
        close.setGeneratedAt(LocalDateTime.now());
        if (close.getCreatedAt() == null) {
            close.setCreatedAt(LocalDateTime.now());
        }
        if (close.getId() == null || dayCloseMapper.selectById(close.getId()) == null) {
            dayCloseMapper.insert(close);
        } else {
            dayCloseMapper.updateById(close);
        }
        // 门店日汇总（报表库同构表）
        RptStoreDaily daily = storeDailyMapper.selectOne(new LambdaQueryWrapper<RptStoreDaily>()
                .eq(RptStoreDaily::getStoreId, sid).eq(RptStoreDaily::getBusinessDate, date).last("LIMIT 1"));
        if (daily == null) {
            daily = new RptStoreDaily();
            daily.setId(idGen.next());
            daily.setTenantId(Ctx.tenantId());
            daily.setStoreId(sid);
            daily.setBusinessDate(date);
        }
        daily.setOrderCount(orders);
        daily.setDineInCount(close.getDineInCount());
        daily.setTakeoutCount(close.getTakeoutCount());
        daily.setGrouponCount(close.getGrouponCount());
        daily.setRetailCount(close.getRetailCount());
        daily.setGuestCount(close.getGuestCount());
        daily.setOriginalAmount(close.getOriginalAmount());
        daily.setDiscountAmount(close.getDiscountAmount());
        daily.setPayableAmount(close.getPayableAmount());
        daily.setPaidAmount(close.getPaidAmount());
        daily.setCreditAmount(close.getCreditAmount());
        daily.setRefundAmount(close.getRefundAmount());
        daily.setCostAmount(close.getCostAmount());
        daily.setGrossProfit(close.getGrossProfit());
        daily.setGrossRate(close.getGrossRate());
        daily.setAvgPrice(close.getAvgPrice());
        daily.setUpdatedAt(LocalDateTime.now());
        if (storeDailyMapper.selectById(daily.getId()) == null) {
            storeDailyMapper.insert(daily);
        } else {
            storeDailyMapper.updateById(daily);
        }
        return Map.of("dayCloseId", close.getId(), "closeNo", close.getCloseNo(), "orderCount", orders,
                "paidAmount", paid);
    }

    public Map<String, Object> dayClosePage(Long storeId, String businessDate, int pageNum, int pageSize) {
        Long sid = resolveStore(storeId);
        List<Object> args = new ArrayList<>(List.of(sid));
        String where = " WHERE store_id = ?";
        if (businessDate != null && !businessDate.isBlank()) {
            where += " AND business_date = ?";
            args.add(businessDate);
        }
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM fin_day_close" + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((pageNum - 1) * pageSize);
        return Map.of("total", total, "records", jdbc.queryForList(
                "SELECT * FROM fin_day_close" + where + " ORDER BY business_date DESC, id DESC LIMIT ? OFFSET ?",
                args.toArray()));
    }

    @Transactional
    public void dayCloseAction(Long id, String action) {
        FinDayClose close = dayCloseMapper.selectById(id);
        if (close == null) {
            throw new BizException("日结记录不存在");
        }
        if ("review".equals(action)) {
            if (close.getStatus() != 1) {
                throw new BizException("仅待复核记录可复核");
            }
            close.setStatus(2);
            close.setReviewedBy(Ctx.userId());
            close.setReviewedAt(LocalDateTime.now());
        } else if ("lock".equals(action)) {
            if (close.getStatus() != 2) {
                throw new BizException("仅已复核记录可锁定");
            }
            close.setStatus(3);
            close.setLockedAt(LocalDateTime.now());
        } else {
            throw new BizException("未知操作");
        }
        dayCloseMapper.updateById(close);
    }

    // ---------------- 工具 ----------------
    private void ensureDayOpen(Long storeId, LocalDate date) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT status FROM fin_day_close WHERE store_id = ? AND business_date = ?", storeId, date);
        if (!rows.isEmpty() && ((Number) rows.get(0).get("status")).intValue() == 3) {
            throw new BizException("该营业日已锁定，禁止退款/反结账");
        }
    }

    private Long currentShiftId(Long storeId) {
        List<Long> ids = jdbc.queryForList("""
                SELECT id FROM trade_shift WHERE store_id = ? AND cashier_id = ? AND status = 0
                ORDER BY id DESC LIMIT 1
                """, Long.class, storeId, Ctx.userId());
        return ids.isEmpty() ? 0L : ids.get(0);
    }

    private TradeOrder mustOrder(Long id) {
        TradeOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BizException(404, "订单不存在");
        }
        return order;
    }

    private Long resolveStore(Long storeId) {
        Long sid = storeId == null ? 0L : storeId;
        if (sid <= 0) {
            sid = Ctx.currentStoreId();
        }
        if (sid == null || sid == 0) {
            throw new BizException("请先选择门店");
        }
        if (!Ctx.hasStore(sid)) {
            throw new BizException(403, "无权访问该门店");
        }
        return sid;
    }

    private LocalDate businessDate(Long storeId) {
        return LocalDate.now();
    }

    private record MemberInfo(Long id, String cardNo) {
    }

    private MemberInfo loadMember(Long memberId) {
        if (memberId == null || memberId == 0) {
            return new MemberInfo(null, "");
        }
        MemMember m = memberMapper.selectById(memberId);
        return m == null ? new MemberInfo(null, "") : new MemberInfo(m.getId(), m.getCardNo());
    }

    private void appendAmounts(TradeOrder o, BigDecimal dish, BigDecimal promo, BigDecimal coupon, BigDecimal member) {
        o.setDishDiscountAmount(dish);
        o.setPromoDiscountAmount(promo);
        o.setCouponDiscountAmount(coupon);
        o.setMemberDiscountAmount(member);
        o.setOtherDiscountAmount(BigDecimal.ZERO);
        o.setDiscountAmount(dish.add(promo).add(coupon).add(member));
        o.setServiceCharge(BigDecimal.ZERO);
        o.setPackFee(BigDecimal.ZERO);
        o.setRoundOff(BigDecimal.ZERO);
        o.setCreditAmount(BigDecimal.ZERO);
        o.setRefundAmount(BigDecimal.ZERO);
        o.setCostAmount(BigDecimal.ZERO);
        o.setGrossProfit(BigDecimal.ZERO);
    }

    private String defaultMethod(int payType) {
        return switch (payType) {
            case 1 -> "CASH";
            case 2 -> "WECHAT";
            case 3 -> "ALIPAY";
            case 4 -> "BANK";
            case 5 -> "MEMBER";
            case 6 -> "CREDIT";
            case 7 -> "GROUPON";
            default -> "OTHER";
        };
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
        if (v == null) {
            return 0L;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private int intOf(Object v, int def) {
        if (v == null) {
            return def;
        }
        try {
            return Integer.parseInt(String.valueOf(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}

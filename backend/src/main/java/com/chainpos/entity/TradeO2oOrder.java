package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 外卖平台订单（美团/饿了么/抖音）
 */
@Data
@TableName("trade_o2o_order")
public class TradeO2oOrder {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String platform;
    private String platformOrderNo;
    private String platformShopId;
    private Long orderId;
    private String platformStatus;
    private Integer orderStatus;
    private Integer orderType;
    private BigDecimal goodsAmount;
    private BigDecimal packageFee;
    private BigDecimal deliveryFee;
    private BigDecimal platformDiscount;
    private BigDecimal merchantDiscount;
    private BigDecimal commissionAmount;
    private BigDecimal payableAmount;
    private BigDecimal settleAmount;
    private String receiverName;
    private String receiverPhone;
    private String receiverAddress;
    private LocalDateTime expectedTime;
    private LocalDateTime acceptAt;
    private LocalDateTime finishAt;
    private String cancelReason;
    private String rawJson;
    private Integer reconcileStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

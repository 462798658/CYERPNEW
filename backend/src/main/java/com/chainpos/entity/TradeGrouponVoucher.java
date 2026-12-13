package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 团购券核销记录（美团/抖音）
 */
@Data
@TableName("trade_groupon_voucher")
public class TradeGrouponVoucher {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String platform;
    private String voucherCode;
    private String voucherName;
    private String grouponId;
    private BigDecimal faceAmount;
    private BigDecimal verifyAmount;
    private Long orderId;
    private Integer status;
    private LocalDateTime verifyAt;
    private Long verifyBy;
    private LocalDateTime reverseAt;
    private String reverseReason;
    private BigDecimal settleAmount;
    private Integer reconcileStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

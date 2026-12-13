package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 订单主表（按 business_date RANGE 分区）
 */
@Data
@TableName("trade_order")
public class TradeOrder {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String orderNo;
    private Integer orderType;
    private Integer channel;
    private Long tableSessionId;
    private Long tableId;
    private String tableName;
    private String queueNo;
    private Long memberId;
    private String memberCardNo;
    private Integer guestCount;
    private Integer status;
    private String sourcePlatform;
    private String platformOrderNo;
    private BigDecimal originalAmount;
    private BigDecimal dishDiscountAmount;
    private BigDecimal promoDiscountAmount;
    private BigDecimal couponDiscountAmount;
    private BigDecimal memberDiscountAmount;
    private BigDecimal otherDiscountAmount;
    private BigDecimal discountAmount;
    private BigDecimal serviceCharge;
    private BigDecimal packFee;
    private BigDecimal roundOff;
    private BigDecimal payableAmount;
    private BigDecimal paidAmount;
    private BigDecimal creditAmount;
    private BigDecimal refundAmount;
    private BigDecimal costAmount;
    private BigDecimal grossProfit;
    private Long cashierId;
    private Long waiterId;
    private Long shiftId;
    private LocalDateTime checkoutAt;
    private Integer checkoutType;
    private String cancelReason;
    private Integer isOffline;
    private LocalDateTime syncedAt;
    private Integer printCount;
    private Integer invoiceStatus;
    private Integer settlementStatus;
    private String remark;
    private Long createdBy;
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;
}

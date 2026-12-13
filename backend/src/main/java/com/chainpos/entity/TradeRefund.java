package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 退款单
 */
@Data
@TableName("trade_refund")
public class TradeRefund {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String refundNo;
    private Long orderId;
    private Long paymentId;
    private Integer refundType;
    private BigDecimal amount;
    private String reason;
    private Integer status;
    private Long applyBy;
    private Long approveBy;
    private LocalDateTime approveAt;
    private String approveRemark;
    private String channelRefundNo;
    private LocalDateTime refundAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

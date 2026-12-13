package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 支付流水（按 business_date 分区）
 */
@Data
@TableName("trade_payment")
public class TradePayment {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String payNo;
    private Long orderId;
    private Long payMethodId;
    private String methodCode;
    private Integer payType;
    private BigDecimal amount;
    private BigDecimal receivedAmount;
    private BigDecimal changeAmount;
    private String channelTradeNo;
    private String channelStatus;
    private Integer status;
    private Long merchantId;
    private Long cashierId;
    private Long shiftId;
    private LocalDateTime paidAt;
    private LocalDateTime callbackAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

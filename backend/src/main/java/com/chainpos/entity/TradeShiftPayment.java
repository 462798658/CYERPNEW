package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 交班支付方式汇总
 */
@Data
@TableName("trade_shift_payment")
public class TradeShiftPayment {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long shiftId;
    private Integer payType;
    private String methodCode;
    private Integer payCount;
    private BigDecimal payAmount;
    private Integer refundCount;
    private BigDecimal refundAmount;
    private BigDecimal netAmount;
    private LocalDateTime createdAt;
}

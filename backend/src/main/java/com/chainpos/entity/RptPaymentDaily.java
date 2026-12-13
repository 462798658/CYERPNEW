package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 支付方式日汇总
 */
@Data
@TableName("rpt_payment_daily")
public class RptPaymentDaily {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String methodCode;
    private String methodName;
    private Integer payType;
    private Integer payCount;
    private BigDecimal payAmount;
    private Integer refundCount;
    private BigDecimal refundAmount;
    private BigDecimal netAmount;
    private BigDecimal feeAmount;
    private LocalDateTime updatedAt;
}

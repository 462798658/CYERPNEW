package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 企业挂账结算单
 */
@Data
@TableName("trade_credit_settlement")
public class TradeCreditSettlement {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String settleNo;
    private Long corpId;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private Integer billCount;
    private BigDecimal amount;
    private String payMethod;
    private String payRefNo;
    private Integer status;
    private Long settledBy;
    private LocalDateTime settledAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 企业挂账单据
 */
@Data
@TableName("trade_credit_bill")
public class TradeCreditBill {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String billNo;
    private Long orderId;
    private Long corpId;
    private Long signerId;
    private String signerName;
    private BigDecimal amount;
    private BigDecimal settledAmount;
    private Integer status;
    private LocalDateTime billAt;
    private LocalDate dueDate;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

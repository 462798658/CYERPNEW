package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 交班记录
 */
@Data
@TableName("trade_shift")
public class TradeShift {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String shiftNo;
    private LocalDate businessDate;
    private String shiftName;
    private Long cashierId;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Integer status;
    private Integer orderCount;
    private BigDecimal orderAmount;
    private BigDecimal paidAmount;
    private BigDecimal refundAmount;
    private BigDecimal creditAmount;
    private BigDecimal cashShould;
    private BigDecimal cashActual;
    private BigDecimal cashDiff;
    private BigDecimal openingBalance;
    private Long handoverUserId;
    private Long auditUserId;
    private LocalDateTime auditAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

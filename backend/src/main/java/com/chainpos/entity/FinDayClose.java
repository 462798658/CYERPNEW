package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 门店日结（营业日报）
 */
@Data
@TableName("fin_day_close")
public class FinDayClose {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String closeNo;
    private Integer status;
    private Integer orderCount;
    private Integer dineInCount;
    private Integer takeoutCount;
    private Integer grouponCount;
    private Integer retailCount;
    private Integer guestCount;
    private BigDecimal originalAmount;
    private BigDecimal discountAmount;
    private BigDecimal serviceCharge;
    private BigDecimal roundOff;
    private BigDecimal payableAmount;
    private BigDecimal paidAmount;
    private BigDecimal creditAmount;
    private Integer refundCount;
    private BigDecimal refundAmount;
    private BigDecimal costAmount;
    private BigDecimal grossProfit;
    private BigDecimal grossRate;
    private BigDecimal avgPrice;
    private BigDecimal memberAmount;
    private BigDecimal rechargeAmount;
    private BigDecimal diffAmount;
    private String remark;
    private LocalDateTime generatedAt;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime lockedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

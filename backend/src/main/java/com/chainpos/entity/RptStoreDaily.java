package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 门店日汇总（首页/日报）
 */
@Data
@TableName("rpt_store_daily")
public class RptStoreDaily {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private Integer orderCount;
    private Integer dineInCount;
    private Integer takeoutCount;
    private Integer grouponCount;
    private Integer retailCount;
    private Integer guestCount;
    private Integer tableCount;
    private BigDecimal turnoverRate;
    private BigDecimal originalAmount;
    private BigDecimal discountAmount;
    private BigDecimal payableAmount;
    private BigDecimal paidAmount;
    private BigDecimal creditAmount;
    private BigDecimal refundAmount;
    private Integer refundCount;
    private BigDecimal costAmount;
    private BigDecimal grossProfit;
    private BigDecimal grossRate;
    private BigDecimal avgPrice;
    private BigDecimal memberAmount;
    private Integer memberOrderCount;
    private BigDecimal couponAmount;
    private BigDecimal targetAmount;
    private BigDecimal completeRate;
    private LocalDateTime updatedAt;
}

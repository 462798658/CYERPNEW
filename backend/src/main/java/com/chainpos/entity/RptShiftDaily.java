package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 收银员日汇总
 */
@Data
@TableName("rpt_shift_daily")
public class RptShiftDaily {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private Long cashierId;
    private String cashierName;
    private Integer shiftCount;
    private Integer orderCount;
    private BigDecimal paidAmount;
    private BigDecimal refundAmount;
    private BigDecimal cashAmount;
    private BigDecimal cashDiff;
    private BigDecimal avgPrice;
    private LocalDateTime updatedAt;
}

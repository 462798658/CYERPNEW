package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 对账批次
 */
@Data
@TableName("fin_reconcile")
public class FinReconcile {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private String reconcileNo;
    private Integer reconcileType;
    private String channelCode;
    private BigDecimal channelTotal;
    private BigDecimal localTotal;
    private BigDecimal diffTotal;
    private Integer diffCount;
    private Integer status;
    private Long handledBy;
    private LocalDateTime handledAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

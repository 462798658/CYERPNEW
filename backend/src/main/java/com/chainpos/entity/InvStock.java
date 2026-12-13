package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 实时库存（汇总结果，流水为事实来源）
 */
@Data
@TableName("inv_stock")
public class InvStock {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long warehouseId;
    private Long materialId;
    private BigDecimal qty;
    private BigDecimal lockedQty;
    private BigDecimal costPrice;
    private BigDecimal amount;
    private LocalDateTime lastInAt;
    private LocalDateTime lastOutAt;
    private LocalDateTime updatedAt;
    private Integer version;
}

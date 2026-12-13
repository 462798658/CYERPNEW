package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存设置
 */
@Data
@TableName("inv_setting")
public class InvSetting {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Integer deductTiming;
    private Integer costMethod;
    private Integer allowNegative;
    private Integer negativeAlert;
    private Integer autoPurchase;
    private BigDecimal checkDiffLimit;
    private Long defaultWarehouseId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

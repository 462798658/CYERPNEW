package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 必点菜设置
 */
@Data
@TableName("prod_required_dish")
public class ProdRequiredDish {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String ruleName;
    private Long dishId;
    private BigDecimal requiredQty;
    private Integer qtyMode;
    private Integer orderType;
    private Integer applyScope;
    private String scopeIds;
    private LocalTime timeStart;
    private LocalTime timeEnd;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

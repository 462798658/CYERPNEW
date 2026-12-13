package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 菜品原料配方（BOM）
 */
@Data
@TableName("inv_dish_recipe")
public class InvDishRecipe {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long dishId;
    private Long skuId;
    private Long materialId;
    private BigDecimal qty;
    private BigDecimal lossRate;
    private Long unitId;
    private Integer isMain;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

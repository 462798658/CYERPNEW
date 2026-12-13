package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 一菜多吃设置
 */
@Data
@TableName("prod_multi_eat")
public class ProdMultiEat {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long dishId;
    private String eatName;
    private BigDecimal addPrice;
    private String kitchenDept;
    private Integer isDefault;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

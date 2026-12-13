package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 套餐明细
 */
@Data
@TableName("prod_combo_item")
public class ProdComboItem {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long comboId;
    private Integer groupNo;
    private Long dishId;
    private BigDecimal qty;
    private Integer isOptional;
    private Integer chooseMin;
    private Integer chooseMax;
    private BigDecimal addPrice;
    private Integer canRepeat;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 套餐设置
 */
@Data
@TableName("prod_combo")
public class ProdCombo {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long dishId;
    private Integer comboType;
    private Integer priceMode;
    private BigDecimal comboPrice;
    private BigDecimal discountRate;
    private String chooseGroups;
    private LocalDate validStart;
    private LocalDate validEnd;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

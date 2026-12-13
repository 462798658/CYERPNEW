package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 菜品日汇总（热销/滞销/成本分析）
 */
@Data
@TableName("rpt_dish_daily")
public class RptDishDaily {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private Long dishId;
    private String dishName;
    private Long categoryId;
    private String categoryName;
    private BigDecimal saleQty;
    private BigDecimal returnQty;
    private BigDecimal saleAmount;
    private BigDecimal originalAmount;
    private BigDecimal discountAmount;
    private BigDecimal costAmount;
    private BigDecimal grossProfit;
    private Integer orderCount;
    private Integer rankNo;
    private LocalDateTime updatedAt;
}

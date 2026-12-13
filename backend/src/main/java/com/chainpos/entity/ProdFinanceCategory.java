package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 财务分类（收入科目映射）
 */
@Data
@TableName("prod_finance_category")
public class ProdFinanceCategory {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String fcCode;
    private String fcName;
    private Integer revenueType;
    private BigDecimal costRatio;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 提成规则（菜品/预订/充值/消费）
 */
@Data
@TableName("prod_commission_rule")
public class ProdCommissionRule {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String ruleName;
    private Integer bizType;
    private Integer targetType;
    private String targetIds;
    private Integer calcType;
    private BigDecimal calcValue;
    private Integer baseField;
    private Integer excludeDiscount;
    private Integer beneficiary;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer priority;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

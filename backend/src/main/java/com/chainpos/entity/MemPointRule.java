package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 消费积分规则
 */
@Data
@TableName("mem_point_rule")
public class MemPointRule {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String ruleName;
    private Integer calcType;
    private BigDecimal pointValue;
    private String categoryRates;
    private String memberLevelExtra;
    private Integer excludeDiscount;
    private Long maxPoints;
    private Integer validMonths;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

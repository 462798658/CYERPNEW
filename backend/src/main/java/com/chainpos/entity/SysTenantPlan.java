package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * SaaS 套餐/版本
 */
@Data
@TableName("sys_tenant_plan")
public class SysTenantPlan {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String planCode;
    private String planName;
    private BigDecimal price;
    private Integer billingCycle;
    private Integer maxStore;
    private Integer maxUser;
    private Integer maxDish;
    private Integer maxOrderDaily;
    private String features;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}

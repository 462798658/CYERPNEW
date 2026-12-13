package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 租户订阅记录（计费流水）
 */
@Data
@TableName("sys_tenant_subscription")
public class SysTenantSubscription {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long planId;
    private String orderNo;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private BigDecimal amount;
    private Integer payStatus;
    private Integer status;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

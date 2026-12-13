package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 菜品促销活动
 */
@Data
@TableName("mkt_promotion")
public class MktPromotion {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String promoCode;
    private String promoName;
    private Integer promoType;
    private Integer applyScope;
    private String scopeIds;
    private Integer orderType;
    private Integer priority;
    private Integer stackable;
    private Integer memberOnly;
    private String levelIds;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String weekdays;
    private LocalTime timeStart;
    private LocalTime timeEnd;
    private BigDecimal totalBudget;
    private BigDecimal usedBudget;
    private Integer orderLimit;
    private Integer status;
    private Long auditBy;
    private LocalDateTime auditAt;
    private String remark;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}

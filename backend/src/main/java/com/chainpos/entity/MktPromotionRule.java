package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 促销规则明细（满减/折扣/赠品）
 */
@Data
@TableName("mkt_promotion_rule")
public class MktPromotionRule {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long promotionId;
    private Integer ruleGroup;
    private Integer conditionType;
    private BigDecimal conditionValue;
    private Integer benefitType;
    private BigDecimal benefitValue;
    private Long giftDishId;
    private BigDecimal giftQty;
    private BigDecimal maxBenefit;
    private Integer sort;
    private LocalDateTime createdAt;
}

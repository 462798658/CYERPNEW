package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 充值赠送规则
 */
@Data
@TableName("mem_recharge_rule")
public class MemRechargeRule {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String ruleName;
    private Integer ruleType;
    private BigDecimal rechargeAmount;
    private BigDecimal giftAmount;
    private BigDecimal giftRatio;
    private Long giftCouponTemplateId;
    private Long giftPoints;
    private String memberLevelIds;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer perLimit;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

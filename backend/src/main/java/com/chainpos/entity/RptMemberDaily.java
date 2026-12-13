package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 会员日汇总
 */
@Data
@TableName("rpt_member_daily")
public class RptMemberDaily {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private Integer newMemberCount;
    private Integer consumeMemberCount;
    private Integer memberOrderCount;
    private BigDecimal memberAmount;
    private BigDecimal memberOrderRatio;
    private Integer rechargeCount;
    private BigDecimal rechargeAmount;
    private BigDecimal giftAmount;
    private BigDecimal balanceConsume;
    private Long pointsEarned;
    private Long pointsUsed;
    private Integer couponUsedCount;
    private BigDecimal couponAmount;
    private LocalDateTime updatedAt;
}

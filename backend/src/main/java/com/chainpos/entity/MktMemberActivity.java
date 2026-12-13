package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员营销活动
 */
@Data
@TableName("mkt_member_activity")
public class MktMemberActivity {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String activityCode;
    private String activityName;
    private Integer activityType;
    private Integer triggerType;
    private String triggerRule;
    private Integer giftType;
    private Long couponTemplateId;
    private Long giftPoints;
    private BigDecimal giftBalance;
    private BigDecimal giftDiscount;
    private String channel;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private Integer perLimit;
    private Integer sentCount;
    private Integer convertCount;
    private BigDecimal convertAmount;
    private Integer status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

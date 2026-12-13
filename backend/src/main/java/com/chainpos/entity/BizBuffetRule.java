package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 自助餐收费规则
 */
@Data
@TableName("biz_buffet_rule")
public class BizBuffetRule {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String ruleName;
    private BigDecimal adultPrice;
    private BigDecimal childPrice;
    private BigDecimal childHeight;
    private BigDecimal elderPrice;
    private LocalTime timeStart;
    private LocalTime timeEnd;
    private String weekdayLimit;
    private Integer durationLimit;
    private BigDecimal wasteCharge;
    private String includeDishes;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

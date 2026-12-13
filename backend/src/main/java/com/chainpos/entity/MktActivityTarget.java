package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 营销活动目标人群
 */
@Data
@TableName("mkt_activity_target")
public class MktActivityTarget {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long activityId;
    private Integer targetType;
    private Long targetId;
    private String targetValue;
    private Integer estimateCount;
    private LocalDateTime createdAt;
}

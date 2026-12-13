package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 营销触达与转化记录
 */
@Data
@TableName("mkt_activity_record")
public class MktActivityRecord {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long activityId;
    private Long memberId;
    private String channel;
    private Integer sendStatus;
    private LocalDateTime sendAt;
    private String failReason;
    private Integer isConverted;
    private LocalDateTime convertAt;
    private Long convertOrderId;
    private LocalDateTime createdAt;
}

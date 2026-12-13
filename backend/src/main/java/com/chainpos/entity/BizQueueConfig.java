package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 叫号取餐设置
 */
@Data
@TableName("biz_queue_config")
public class BizQueueConfig {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Integer enable;
    private String ticketPrefix;
    private String queueTypes;
    private String callVoice;
    private Integer overLimit;
    private String screenLayout;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

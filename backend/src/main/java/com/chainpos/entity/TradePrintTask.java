package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 打印任务队列与日志
 */
@Data
@TableName("trade_print_task")
public class TradePrintTask {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String taskNo;
    private Integer taskType;
    private Long orderId;
    private Long printerId;
    private Long templateId;
    private String station;
    private String content;
    private Integer copies;
    private Integer status;
    private Integer retryCount;
    private String errorMsg;
    private Integer isReprint;
    private Long operatorId;
    private LocalDateTime printedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

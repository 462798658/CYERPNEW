package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志（按月分区）
 */
@Data
@TableName("sys_oper_log")
public class SysOperLog {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long userId;
    private String userName;
    private String module;
    private String action;
    private String operType;
    private Long bizId;
    private String requestUri;
    private String httpMethod;
    private String params;
    private Integer resultCode;
    private String errorMsg;
    private String ip;
    private String ua;
    private Integer durationMs;
    private String traceId;
    private LocalDateTime createdAt;
}

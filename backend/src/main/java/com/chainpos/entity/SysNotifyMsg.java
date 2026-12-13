package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息/告警/待办
 */
@Data
@TableName("sys_notify_msg")
public class SysNotifyMsg {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Integer msgType;
    private String bizType;
    private Long bizId;
    private String title;
    private String content;
    private Integer level;
    private Long receiverUserId;
    private String receiverRole;
    private Integer status;
    private Long handledBy;
    private LocalDateTime handledAt;
    private LocalDateTime expireAt;
    private LocalDateTime createdAt;
}

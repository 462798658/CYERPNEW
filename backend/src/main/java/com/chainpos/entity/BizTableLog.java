package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 台位操作日志（换台/并台/清台）
 */
@Data
@TableName("biz_table_log")
public class BizTableLog {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long sessionId;
    private Integer logType;
    private Long fromTableId;
    private Long toTableId;
    private Integer guestCount;
    private Long operatorId;
    private String remark;
    private LocalDateTime createdAt;
}

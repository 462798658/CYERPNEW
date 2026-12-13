package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 订单敏感操作明细（改价/赠菜/撤单/反结账）
 */
@Data
@TableName("trade_sensitive_log")
public class TradeSensitiveLog {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private Integer operType;
    private Long orderId;
    private Long itemId;
    private String beforeValue;
    private String afterValue;
    private BigDecimal amount;
    private String reason;
    private Long operatorId;
    private Long approveId;
    private Integer approveStatus;
    private LocalDateTime createdAt;
}

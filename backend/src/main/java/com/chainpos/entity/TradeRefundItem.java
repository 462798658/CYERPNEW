package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款明细（退菜）
 */
@Data
@TableName("trade_refund_item")
public class TradeRefundItem {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long refundId;
    private Long orderItemId;
    private String dishName;
    private BigDecimal qty;
    private BigDecimal amount;
    private String reason;
    private LocalDateTime createdAt;
}

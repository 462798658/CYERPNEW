package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单优惠明细（含菜品级分摊）
 */
@Data
@TableName("trade_order_discount")
public class TradeOrderDiscount {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long orderId;
    private Long itemId;
    private Integer discountType;
    private Long refId;
    private String refName;
    private BigDecimal ratio;
    private BigDecimal amount;
    private String calcDetail;
    private Long createdBy;
    private Long approveBy;
    private LocalDateTime createdAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单明细做法/加料
 */
@Data
@TableName("trade_order_item_attr")
public class TradeOrderItemAttr {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long orderId;
    private Long itemId;
    private Integer attrType;
    private Long attrId;
    private String attrName;
    private BigDecimal addPrice;
    private BigDecimal qty;
    private LocalDateTime createdAt;
}

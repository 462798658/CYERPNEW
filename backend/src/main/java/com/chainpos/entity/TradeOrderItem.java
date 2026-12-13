package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 订单明细（菜品级）
 */
@Data
@TableName("trade_order_item")
public class TradeOrderItem {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long orderId;
    private LocalDate businessDate;
    private Integer itemNo;
    private Long dishId;
    private Long skuId;
    private String dishCode;
    private String dishName;
    private Long categoryId;
    private Long financeCategoryId;
    private String unitName;
    private String specName;
    private String flavorText;
    private String multiEatName;
    private Long comboParentId;
    private Integer isComboChild;
    private BigDecimal qty;
    private BigDecimal weight;
    private BigDecimal originalPrice;
    private BigDecimal salePrice;
    private BigDecimal originalAmount;
    private BigDecimal discountAmount;
    private BigDecimal netAmount;
    private BigDecimal packFee;
    private BigDecimal costPrice;
    private BigDecimal costAmount;
    private BigDecimal commissionAmount;
    private Integer status;
    private Integer kitchenStatus;
    private String kdsScreen;
    private BigDecimal returnQty;
    private BigDecimal returnAmount;
    private Integer isGift;
    private String remark;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

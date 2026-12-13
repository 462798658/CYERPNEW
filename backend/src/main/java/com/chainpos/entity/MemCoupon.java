package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员优惠券实例
 */
@Data
@TableName("mem_coupon")
public class MemCoupon {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long memberId;
    private Long templateId;
    private String couponCode;
    private String couponName;
    private BigDecimal faceValue;
    private BigDecimal thresholdAmount;
    private Integer status;
    private LocalDateTime receiveAt;
    private LocalDateTime validStart;
    private LocalDateTime validEnd;
    private LocalDateTime usedAt;
    private Long usedOrderId;
    private Long usedStoreId;
    private Integer grantSource;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

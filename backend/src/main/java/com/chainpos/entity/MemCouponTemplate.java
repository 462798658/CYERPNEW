package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 优惠券模板
 */
@Data
@TableName("mem_coupon_template")
public class MemCouponTemplate {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String templateCode;
    private String couponName;
    private Integer couponType;
    private BigDecimal faceValue;
    private BigDecimal discountRate;
    private BigDecimal thresholdAmount;
    private BigDecimal maxDiscount;
    private Long exchangeDishId;
    private Integer validType;
    private LocalDate validStart;
    private LocalDate validEnd;
    private Integer validDays;
    private Integer totalQty;
    private Integer issuedQty;
    private Integer usedQty;
    private Integer perLimit;
    private Integer receiveType;
    private Integer applyScope;
    private String scopeIds;
    private Integer stackable;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

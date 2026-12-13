package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 积分商城兑换订单
 */
@Data
@TableName("mem_mall_order")
public class MemMallOrder {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String orderNo;
    private Long memberId;
    private Long goodsId;
    private String goodsName;
    private Long pointsCost;
    private BigDecimal cashCost;
    private Integer qty;
    private Integer status;
    private Integer receiveType;
    private String receiveInfo;
    private String verifyCode;
    private LocalDateTime verifyAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 积分商城商品
 */
@Data
@TableName("mem_mall_goods")
public class MemMallGoods {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String goodsCode;
    private String goodsName;
    private Integer goodsType;
    private Long dishId;
    private Long couponTemplateId;
    private Long pointsPrice;
    private BigDecimal cashPrice;
    private Integer stockQty;
    private Integer exchangedQty;
    private Integer perLimit;
    private String image;
    private LocalDate validStart;
    private LocalDate validEnd;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

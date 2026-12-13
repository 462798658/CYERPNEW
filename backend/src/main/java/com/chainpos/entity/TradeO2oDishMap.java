package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 外卖平台商品与本地菜品映射
 */
@Data
@TableName("trade_o2o_dish_map")
public class TradeO2oDishMap {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String platform;
    private String platformShopId;
    private String platformItemId;
    private String platformItemName;
    private String platformSkuId;
    private Long dishId;
    private Long skuId;
    private BigDecimal priceRatio;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

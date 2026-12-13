package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 门店菜品售卖关系与本地覆盖
 */
@Data
@TableName("prod_store_dish")
public class ProdStoreDish {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long dishId;
    private Integer saleStatus;
    private BigDecimal salePrice;
    private BigDecimal memberPrice;
    private Integer stockMode;
    private BigDecimal stockQty;
    private Integer soldOut;
    private String localName;
    private Integer isRecommend;
    private Integer priceAuditStatus;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

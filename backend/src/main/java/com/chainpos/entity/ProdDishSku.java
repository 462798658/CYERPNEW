package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 菜品SKU（多规格价格与库存）
 */
@Data
@TableName("prod_dish_sku")
public class ProdDishSku {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long dishId;
    private String skuCode;
    private String specItemIds;
    private String specName;
    private BigDecimal salePrice;
    private BigDecimal memberPrice;
    private BigDecimal costPrice;
    private String barcode;
    private BigDecimal stockQty;
    private Integer status;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

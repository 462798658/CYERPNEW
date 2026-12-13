package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 菜品主档（总部统一/门店独立）
 */
@Data
@TableName("prod_dish")
public class ProdDish {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Integer scopeType;
    private Long sourceDishId;
    private String dishCode;
    private String dishName;
    private String pinyin;
    private String aliasName;
    private Long categoryId;
    private Long financeCategoryId;
    private Long unitId;
    private Integer dishType;
    private Long specGroupId;
    private Long flavorGroupId;
    private BigDecimal salePrice;
    private BigDecimal memberPrice;
    private BigDecimal costPrice;
    private BigDecimal packFee;
    private Integer isWeigh;
    private String kitchenDept;
    private String printStation;
    private Integer stockMode;
    private BigDecimal stockQty;
    private Integer soldOut;
    private String saleTimeJson;
    private BigDecimal minQty;
    private BigDecimal stepQty;
    private Integer allowDiscount;
    private Integer allowCoupon;
    private Integer allowMemberPrice;
    private Integer allowNegative;
    private Integer autoSoldOut;
    private String image;
    private String description;
    private Integer auditStatus;
    private Integer sort;
    private Integer status;
    private String remark;
    private Long createdBy;
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

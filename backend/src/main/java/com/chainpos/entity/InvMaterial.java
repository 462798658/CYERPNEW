package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 原料档案
 */
@Data
@TableName("inv_material")
public class InvMaterial {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String materialCode;
    private String materialName;
    private Long typeId;
    private Long unitId;
    private String spec;
    private String barcode;
    private BigDecimal costPrice;
    private BigDecimal lastCost;
    private BigDecimal safetyStock;
    private BigDecimal maxStock;
    private Integer shelfLifeDays;
    private Integer isSemi;
    private Integer status;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

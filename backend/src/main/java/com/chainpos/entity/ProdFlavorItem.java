package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 做法值
 */
@Data
@TableName("prod_flavor_item")
public class ProdFlavorItem {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long groupId;
    private String itemName;
    private BigDecimal addPrice;
    private Integer isDefault;
    private String kitchenNote;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

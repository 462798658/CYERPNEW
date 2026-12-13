package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员类型
 */
@Data
@TableName("mem_type")
public class MemType {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String typeCode;
    private String typeName;
    private String cardPrefix;
    private Integer cardScope;
    private BigDecimal initBalance;
    private BigDecimal cardPrice;
    private Integer validMonths;
    private BigDecimal discountRate;
    private BigDecimal pointRate;
    private Integer isStored;
    private Integer isDefault;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

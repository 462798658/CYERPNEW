package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员等级
 */
@Data
@TableName("mem_level")
public class MemLevel {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String levelCode;
    private String levelName;
    private Integer levelNo;
    private Integer upgradeType;
    private BigDecimal upgradeValue;
    private BigDecimal discountRate;
    private BigDecimal pointRate;
    private String benefits;
    private String icon;
    private Integer isDefault;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 附加费（服务费/茶位费/包间费）
 */
@Data
@TableName("biz_surcharge")
public class BizSurcharge {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String name;
    private Integer surchargeType;
    private Integer calcType;
    private BigDecimal value;
    private Integer applyScope;
    private String scopeIds;
    private LocalTime timeStart;
    private LocalTime timeEnd;
    private Integer isAuto;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}

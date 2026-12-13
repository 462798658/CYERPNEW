package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 桌台档案
 */
@Data
@TableName("biz_table")
public class BizTable {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long areaId;
    private String tableCode;
    private String tableName;
    private Integer tableType;
    private Integer seatCount;
    private BigDecimal minCharge;
    private BigDecimal serviceChargeRate;
    private Integer status;
    private String qrCode;
    private Integer sort;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

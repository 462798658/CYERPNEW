package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 库存单据主表（全部单据类型统一）
 */
@Data
@TableName("inv_bill")
public class InvBill {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String billNo;
    private Integer billType;
    private Long warehouseId;
    private Long targetWarehouseId;
    private Long supplierId;
    private Long targetStoreId;
    private LocalDate businessDate;
    private BigDecimal totalQty;
    private BigDecimal totalAmount;
    private BigDecimal diffAmount;
    private Integer status;
    private Long applyUserId;
    private Long auditUserId;
    private LocalDateTime auditAt;
    private LocalDateTime executeAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

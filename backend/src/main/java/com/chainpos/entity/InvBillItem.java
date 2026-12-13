package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 库存单据明细
 */
@Data
@TableName("inv_bill_item")
public class InvBillItem {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long billId;
    private Long materialId;
    private String materialName;
    private Long unitId;
    private BigDecimal bookQty;
    private BigDecimal actualQty;
    private BigDecimal qty;
    private BigDecimal diffQty;
    private BigDecimal costPrice;
    private BigDecimal amount;
    private BigDecimal newCostPrice;
    private String batchNo;
    private LocalDate productionDate;
    private LocalDate expireDate;
    private String remark;
    private LocalDateTime createdAt;
}

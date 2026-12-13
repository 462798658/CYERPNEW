package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存流水（按 createdAt 月分区）
 */
@Data
@TableName("inv_stock_txn")
public class InvStockTxn {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long warehouseId;
    private Long materialId;
    private String txnNo;
    private Integer txnType;
    private String bizType;
    private Long bizId;
    private String bizNo;
    private Integer direction;
    private BigDecimal qty;
    private BigDecimal costPrice;
    private BigDecimal amount;
    private BigDecimal qtyBefore;
    private BigDecimal qtyAfter;
    private String batchNo;
    private Long operatorId;
    private String remark;
    private LocalDateTime createdAt;
}

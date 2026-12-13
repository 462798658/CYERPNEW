package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 对账差异明细
 */
@Data
@TableName("fin_reconcile_detail")
public class FinReconcileDetail {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long reconcileId;
    private Long storeId;
    private Integer bizType;
    private Long bizId;
    private String bizNo;
    private String channelNo;
    private BigDecimal localAmount;
    private BigDecimal channelAmount;
    private BigDecimal diffAmount;
    private Integer diffType;
    private Integer status;
    private String handleRemark;
    private Long handledBy;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
}

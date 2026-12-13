package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物品寄存
 */
@Data
@TableName("trade_deposit")
public class TradeDeposit {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String depositNo;
    private Long memberId;
    private String customerName;
    private String customerPhone;
    private String itemName;
    private BigDecimal qty;
    private String unit;
    private LocalDateTime depositAt;
    private LocalDateTime expireAt;
    private Integer status;
    private LocalDateTime takeAt;
    private String takeBy;
    private String remark;
    private Long operatorId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

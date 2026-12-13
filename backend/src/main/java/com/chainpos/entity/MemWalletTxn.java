package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 储值余额流水（唯一事实来源）
 */
@Data
@TableName("mem_wallet_txn")
public class MemWalletTxn {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long memberId;
    private String txnNo;
    private Integer txnType;
    private BigDecimal amount;
    private BigDecimal principalAmount;
    private BigDecimal giftAmount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private String payMethod;
    private Long orderId;
    private Long ruleId;
    private BigDecimal commissionAmount;
    private Long operatorId;
    private String remark;
    private LocalDateTime createdAt;
}

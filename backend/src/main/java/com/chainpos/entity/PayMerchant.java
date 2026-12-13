package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 收款商户号
 */
@Data
@TableName("pay_merchant")
public class PayMerchant {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String merchantNo;
    private String merchantName;
    private Long channelId;
    private String subMchId;
    private String settleAccount;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

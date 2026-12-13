package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付接口配置
 */
@Data
@TableName("pay_channel")
public class PayChannel {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String channelCode;
    private String channelName;
    private Integer channelType;
    private String gatewayUrl;
    private String appId;
    private String mchId;
    private String keyCipher;
    private String certPath;
    private String notifyUrl;
    private BigDecimal feeRate;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

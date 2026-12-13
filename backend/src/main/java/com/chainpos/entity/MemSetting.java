package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 会员设置
 */
@Data
@TableName("mem_setting")
public class MemSetting {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Integer pointEnable;
    private BigDecimal pointRate;
    private BigDecimal pointDeductRatio;
    private BigDecimal pointDeductMaxRate;
    private Integer balancePayEnable;
    private Integer balancePayPassword;
    private BigDecimal balanceDiscount;
    private Integer rechargeEnable;
    private BigDecimal rechargeMin;
    private Integer birthdayGift;
    private Integer memberDay;
    private Integer smsNotify;
    private String extraJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

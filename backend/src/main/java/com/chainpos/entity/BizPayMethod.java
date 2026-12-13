package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 付款方式配置
 */
@Data
@TableName("biz_pay_method")
public class BizPayMethod {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String methodCode;
    private String methodName;
    private Integer payType;
    private Integer isCash;
    private Integer isOnline;
    private Integer isRealIncome;
    private Integer needChange;
    private Long merchantId;
    private String icon;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

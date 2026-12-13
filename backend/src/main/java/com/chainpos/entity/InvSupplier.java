package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供应商档案
 */
@Data
@TableName("inv_supplier")
public class InvSupplier {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String supplierCode;
    private String supplierName;
    private String contactName;
    private String contactPhone;
    private String address;
    private Integer settleType;
    private String bankAccount;
    private Integer status;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

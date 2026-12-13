package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商户注册/实名认证信息
 */
@Data
@TableName("sys_merchant_profile")
public class SysMerchantProfile {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String companyName;
    private String businessLicenseNo;
    private String licenseImg;
    private String legalPerson;
    private String legalIdCipher;
    private String taxNo;
    private String regAddress;
    private String bankName;
    private String bankAccountCipher;
    private String invoiceTitle;
    private Integer auditStatus;
    private String auditRemark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}

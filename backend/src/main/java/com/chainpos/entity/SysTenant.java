package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 租户（商户/品牌），多租户隔离根节点
 */
@Data
@TableName("sys_tenant")
public class SysTenant {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String tenantCode;
    private String tenantName;
    private String shortName;
    private Integer industryType;
    private String contactName;
    private String contactPhone;
    private Integer status;
    private Integer isolationMode;
    private String dbKey;
    private Long planId;
    private LocalDateTime expireAt;
    private Integer maxStore;
    private Integer maxUser;
    private String remark;
    private Long createdBy;
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

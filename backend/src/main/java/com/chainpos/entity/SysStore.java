package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 门店档案
 */
@Data
@TableName("sys_store")
public class SysStore {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long regionId;
    private String storeCode;
    private String storeName;
    private Integer storeType;
    private Integer businessMode;
    private Integer serviceMode;
    private Integer status;
    private String province;
    private String city;
    private String district;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String phone;
    private Long managerUserId;
    private LocalTime openTime;
    private LocalTime closeTime;
    private BigDecimal areaSqm;
    private Integer seatCount;
    private Integer tableCount;
    private Integer priceMode;
    private Integer dishScope;
    private Integer allowNegativeStock;
    private BigDecimal taxRate;
    private Integer invoiceEnable;
    private String printHeader;
    private String remark;
    private Long createdBy;
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

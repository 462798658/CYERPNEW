package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 企业挂账资料
 */
@Data
@TableName("corp_account")
public class CorpAccount {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String corpCode;
    private String corpName;
    private String contactName;
    private String contactPhone;
    private BigDecimal creditLimit;
    private BigDecimal creditUsed;
    private Integer settleCycle;
    private Integer settleDay;
    private BigDecimal discountRate;
    private String invoiceTitle;
    private String taxNo;
    private Integer status;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

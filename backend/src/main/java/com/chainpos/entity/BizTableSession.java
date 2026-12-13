package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 台位会话（开台→用餐→结账→清台）
 */
@Data
@TableName("biz_table_session")
public class BizTableSession {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long tableId;
    private String sessionNo;
    private LocalDate businessDate;
    private Integer status;
    private Integer guestCount;
    private Long memberId;
    private Long orderId;
    private Integer orderCount;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal depositAmount;
    private LocalDateTime openAt;
    private Long openBy;
    private Long waiterUserId;
    private Integer source;
    private String mergedFrom;
    private String remark;
    private LocalDateTime checkoutAt;
    private LocalDateTime clearAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;
}

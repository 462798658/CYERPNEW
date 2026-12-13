package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 预订记录
 */
@Data
@TableName("biz_reservation")
public class BizReservation {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String reservationNo;
    private LocalDate businessDate;
    private Long memberId;
    private String contactName;
    private String contactPhone;
    private LocalDateTime reserveAt;
    private Integer guestCount;
    private Long areaId;
    private Long tableId;
    private Integer status;
    private BigDecimal depositAmount;
    private Integer depositStatus;
    private Integer source;
    private Long salesUserId;
    private Long sessionId;
    private Long orderId;
    private BigDecimal totalAmount;
    private String remark;
    private LocalDateTime arriveAt;
    private String cancelReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
}

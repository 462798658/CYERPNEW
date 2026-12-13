package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 预订菜品（预点菜）
 */
@Data
@TableName("biz_reservation_dish")
public class BizReservationDish {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long reservationId;
    private Long dishId;
    private String dishName;
    private String specName;
    private BigDecimal qty;
    private BigDecimal price;
    private String remark;
    private LocalDateTime createdAt;
}

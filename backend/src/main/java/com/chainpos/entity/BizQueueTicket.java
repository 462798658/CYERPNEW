package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 叫号取餐票
 */
@Data
@TableName("biz_queue_ticket")
public class BizQueueTicket {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String ticketNo;
    private String queueType;
    private LocalDate businessDate;
    private Integer guestCount;
    private Integer status;
    private Long orderId;
    private LocalDateTime takeAt;
    private LocalDateTime callAt;
    private LocalDateTime seatAt;
    private Integer callTimes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

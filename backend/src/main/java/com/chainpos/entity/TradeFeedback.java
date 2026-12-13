package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 顾客意见反馈
 */
@Data
@TableName("trade_feedback")
public class TradeFeedback {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private LocalDate businessDate;
    private Long orderId;
    private Long tableId;
    private Long memberId;
    private Integer feedbackType;
    private Integer score;
    private String content;
    private String images;
    private String contact;
    private Integer status;
    private String reply;
    private Long replyBy;
    private LocalDateTime replyAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

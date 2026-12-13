package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 单号序列（DB 兜底，正常走 Redis INCR）
 */
@Data
@TableName("trade_no_seq")
public class TradeNoSeq {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String seqType;
    private LocalDate seqDate;
    private Long currentVal;
    private Integer step;
    private LocalDateTime updatedAt;
}

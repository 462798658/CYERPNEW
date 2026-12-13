package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 积分流水
 */
@Data
@TableName("mem_point_txn")
public class MemPointTxn {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private Long memberId;
    private String txnNo;
    private Integer txnType;
    private Long points;
    private Long pointsBefore;
    private Long pointsAfter;
    private Long orderId;
    private Long refId;
    private LocalDateTime expireAt;
    private Long operatorId;
    private String remark;
    private LocalDateTime createdAt;
}

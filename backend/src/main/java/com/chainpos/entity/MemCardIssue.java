package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 发卡记录
 */
@Data
@TableName("mem_card_issue")
public class MemCardIssue {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String cardNo;
    private Long memberId;
    private Long memberTypeId;
    private Integer issueType;
    private BigDecimal payAmount;
    private BigDecimal initBalance;
    private LocalDate validStart;
    private LocalDate validEnd;
    private Integer status;
    private Long operatorId;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

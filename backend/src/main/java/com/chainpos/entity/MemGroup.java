package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会员分群
 */
@Data
@TableName("mem_group")
public class MemGroup {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String groupCode;
    private String groupName;
    private Integer groupType;
    private String ruleJson;
    private Integer memberCount;
    private LocalDateTime refreshAt;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

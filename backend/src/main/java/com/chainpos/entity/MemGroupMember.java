package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分群成员
 */
@Data
@TableName("mem_group_member")
public class MemGroupMember {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long groupId;
    private Long memberId;
    private Integer source;
    private LocalDateTime joinAt;
}

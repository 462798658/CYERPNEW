package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户可访问门店（数据范围展开结果）
 */
@Data
@TableName("sys_user_store")
public class SysUserStore {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long userId;
    private Long storeId;
    private Integer isDefault;
    private LocalDateTime createdAt;
}

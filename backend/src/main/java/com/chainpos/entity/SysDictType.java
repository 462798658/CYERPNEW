package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 字典类型
 */
@Data
@TableName("sys_dict_type")
public class SysDictType {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String dictCode;
    private String dictName;
    private Integer isSystem;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

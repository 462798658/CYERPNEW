package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 做法组
 */
@Data
@TableName("prod_flavor_group")
public class ProdFlavorGroup {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String groupCode;
    private String groupName;
    private Integer isRequired;
    private Integer maxChoose;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

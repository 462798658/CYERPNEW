package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统/门店参数配置（扫码点餐、KDS、打印等）
 */
@Data
@TableName("sys_config")
public class SysConfig {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String configGroup;
    private String configKey;
    private String configValue;
    private Integer valueType;
    private Integer isEncrypted;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

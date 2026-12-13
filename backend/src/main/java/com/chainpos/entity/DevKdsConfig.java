package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * KDS 厨显设置
 */
@Data
@TableName("dev_kds_config")
public class DevKdsConfig {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String screenName;
    private Integer screenType;
    private String categoryIds;
    private Long deviceId;
    private Integer timeoutMinutes;
    private Integer autoComplete;
    private Integer callVoice;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 短信服务配置
 */
@Data
@TableName("sys_sms_config")
public class SysSmsConfig {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String provider;
    private String accessKey;
    private String secretCipher;
    private String signName;
    private String templateCode;
    private Integer balance;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

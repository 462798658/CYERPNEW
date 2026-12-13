package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序授权
 */
@Data
@TableName("sys_miniapp_auth")
public class SysMiniappAuth {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String appId;
    private String appSecretCipher;
    private Integer authStatus;
    private LocalDateTime authTime;
    private LocalDateTime tokenExpireAt;
    private String scopeJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

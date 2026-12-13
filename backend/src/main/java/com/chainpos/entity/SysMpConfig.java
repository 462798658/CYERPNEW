package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公众号设置
 */
@Data
@TableName("sys_mp_config")
public class SysMpConfig {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private String mpAppId;
    private String mpAppSecretCipher;
    private String originalId;
    private String verifyToken;
    private String aesKey;
    private String menuJson;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

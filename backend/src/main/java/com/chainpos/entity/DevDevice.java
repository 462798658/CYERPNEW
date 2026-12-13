package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备管理（收银机/KDS/自助机）
 */
@Data
@TableName("dev_device")
public class DevDevice {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String deviceCode;
    private String deviceName;
    private Integer deviceType;
    private String osInfo;
    private String appVersion;
    private String ip;
    private String mac;
    private Integer status;
    private LocalDateTime lastHeartbeat;
    private LocalDateTime offlineAlertAt;
    private LocalDateTime activateAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 打印设置
 */
@Data
@TableName("dev_printer")
public class DevPrinter {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String printerCode;
    private String printerName;
    private Integer printerType;
    private Integer connectType;
    private String ip;
    private Integer port;
    private String sn;
    private Integer paperWidth;
    private Long templateId;
    private String station;
    private String categoryIds;
    private Integer copies;
    private Integer isDefault;
    private Integer status;
    private LocalDateTime lastOnlineAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

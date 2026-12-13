package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 员工账号（RBAC 主体）
 */
@Data
@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String employeeNo;
    private String username;
    private String passwordHash;
    private String realName;
    private String phoneCipher;
    private String phoneHash;
    private String avatar;
    private Integer gender;
    private String position;
    private Integer isPlatformAdmin;
    private Integer status;
    private LocalDateTime pwdUpdatedAt;
    private LocalDateTime lastLoginAt;
    private String lastLoginIp;
    private String remark;
    private Long createdBy;
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer deletedFlag;
}

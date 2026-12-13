package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 菜单/按钮/接口权限树
 */
@Data
@TableName("sys_menu")
public class SysMenu {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long parentId;
    private String menuName;
    private Integer menuType;
    private String permissionCode;
    private String routePath;
    private String component;
    private String icon;
    private Integer clientType;
    private Integer platformOnly;
    private Integer visible;
    private Integer keepAlive;
    private Integer sort;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

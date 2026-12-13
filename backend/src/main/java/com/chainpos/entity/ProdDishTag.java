package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 菜品-角标关系
 */
@Data
@TableName("prod_dish_tag")
public class ProdDishTag {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long dishId;
    private Long tagId;
    private LocalDateTime createdAt;
}

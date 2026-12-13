package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 企业挂账签单人
 */
@Data
@TableName("corp_signer")
public class CorpSigner {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long corpId;
    private String signerName;
    private String signerPhone;
    private String signerDept;
    private Integer signType;
    private String signPassword;
    private Integer status;
    private LocalDateTime createdAt;
}

package com.chainpos.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 会员资料（余额/积分为汇总值，变更必须走流水）
 */
@Data
@TableName("mem_member")
public class MemMember {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long tenantId;
    private Long storeId;
    private String memberNo;
    private String cardNo;
    private String memberName;
    private String nickname;
    private String phoneCipher;
    private String phoneHash;
    private Integer gender;
    private LocalDate birthday;
    private String avatar;
    private Long memberTypeId;
    private Long levelId;
    private String wechatOpenid;
    private String wechatUnionid;
    private Long registerStoreId;
    private LocalDateTime registerAt;
    private Integer source;
    private BigDecimal totalConsume;
    private Integer consumeCount;
    private LocalDateTime lastConsumeAt;
    private BigDecimal balance;
    private BigDecimal giftBalance;
    private Long points;
    private Integer status;
    private String tags;
    private String remark;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private Integer version;
}

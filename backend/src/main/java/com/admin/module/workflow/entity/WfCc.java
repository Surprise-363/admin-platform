package com.admin.module.workflow.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("wf_cc")
public class WfCc {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long instanceId;
    private Long userId;
    private String userName;
    private Integer readFlag;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(exist = false)
    private String instanceTitle;
    @TableField(exist = false)
    private String initiatorName;
    @TableField(exist = false)
    private LocalDateTime instanceCreateTime;
}
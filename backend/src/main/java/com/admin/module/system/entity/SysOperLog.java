package com.admin.module.system.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_oper_log")
public class SysOperLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String module;
    private String operType;
    private String method;
    private String uri;
    private String ip;
    private String params;
    private String result;
    private Long duration;
    private Integer status;
    private String errorMsg;
    private Long operId;
    private String operName;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
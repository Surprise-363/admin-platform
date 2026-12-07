package com.admin.module.workflow.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("wf_task")
public class WfTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long instanceId;
    private String nodeId;
    private String nodeName;
    private Long assigneeId;
    private String assigneeName;
    private String status;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    private LocalDateTime completeTime;

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String instanceTitle;
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String initiatorName;
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private LocalDateTime instanceCreateTime;
}
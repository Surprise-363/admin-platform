package com.admin.module.workflow.dto;

import lombok.Data;

import java.util.List;

@Data
public class WfNode {
    private String id;
    private String type;
    private String name;
    private String assigneeType;
    private List<Long> assigneeIds;
    private String mode;
    private String condition;
}
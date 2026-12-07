package com.admin.module.workflow.dto;

import lombok.Data;

import java.util.List;

@Data
public class WfNodeConfig {
    private List<WfNode> nodes;
}
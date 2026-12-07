package com.admin.module.workflow.dto;

import lombok.Data;

import java.util.List;

@Data
public class WfFormField {
    private String key;
    private String label;
    private String type;
    private Boolean required;
    private List<String> options;
}
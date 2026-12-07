package com.admin.module.workflow.service;

import com.admin.common.BizException;
import com.admin.common.JsonUtils;
import com.admin.common.PageResult;
import com.admin.module.workflow.dto.WfFormField;
import com.admin.module.workflow.dto.WfNode;
import com.admin.module.workflow.dto.WfNodeConfig;
import com.admin.module.workflow.entity.WfDefinition;
import com.admin.module.workflow.entity.WfInstance;
import com.admin.module.workflow.mapper.WfDefinitionMapper;
import com.admin.module.workflow.mapper.WfInstanceMapper;
import com.admin.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class WfDefinitionService {

    private final WfDefinitionMapper definitionMapper;
    private final WfInstanceMapper instanceMapper;

    public PageResult<WfDefinition> page(String keyword, Integer status, long page, long size) {
        LambdaQueryWrapper<WfDefinition> qw = Wrappers.<WfDefinition>lambdaQuery();
        if (StringUtils.hasText(keyword)) {
            qw.and(w -> w.like(WfDefinition::getName, keyword).or().like(WfDefinition::getCode, keyword));
        }
        if (status != null) {
            qw.eq(WfDefinition::getStatus, status);
        }
        qw.orderByDesc(WfDefinition::getId);
        Page<WfDefinition> result = definitionMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(result.getRecords(), result.getTotal());
    }

    public WfDefinition detail(Long id) {
        WfDefinition definition = definitionMapper.selectById(id);
        if (definition == null) {
            throw new BizException("流程定义不存在");
        }
        return definition;
    }

    @Transactional
    public void save(WfDefinition definition) {
        if (!StringUtils.hasText(definition.getName()) || !StringUtils.hasText(definition.getCode())) {
            throw new BizException("流程名称和编码不能为空");
        }
        WfDefinition same = definitionMapper.selectOne(Wrappers.<WfDefinition>lambdaQuery()
                .eq(WfDefinition::getCode, definition.getCode()));
        if (same != null && !Objects.equals(same.getId(), definition.getId())) {
            throw new BizException("流程编码已存在");
        }
        validateForm(definition.getFormConfig());
        validateNodes(definition.getNodeConfig());
        if (definition.getStatus() == null) {
            definition.setStatus(0);
        }
        if (definition.getId() == null) {
            definition.setCreateBy(SecurityUtils.username());
            definitionMapper.insert(definition);
        } else {
            detail(definition.getId());
            definitionMapper.updateById(definition);
        }
    }

    public void publish(Long id) {
        WfDefinition definition = detail(id);
        validateForm(definition.getFormConfig());
        validateNodes(definition.getNodeConfig());
        definition.setStatus(1);
        definitionMapper.updateById(definition);
    }

    public void unpublish(Long id) {
        WfDefinition definition = detail(id);
        definition.setStatus(0);
        definitionMapper.updateById(definition);
    }

    @Transactional
    public void delete(Long id) {
        Long count = instanceMapper.selectCount(Wrappers.<WfInstance>lambdaQuery()
                .eq(WfInstance::getDefinitionId, id));
        if (count != null && count > 0) {
            throw new BizException("该流程存在实例记录，不能删除");
        }
        definitionMapper.deleteById(id);
    }

    public List<WfDefinition> startable() {
        return definitionMapper.selectList(Wrappers.<WfDefinition>lambdaQuery()
                .eq(WfDefinition::getStatus, 1).orderByAsc(WfDefinition::getName));
    }

    public WfDefinition startInfo(Long id) {
        WfDefinition definition = detail(id);
        if (definition.getStatus() == null || definition.getStatus() != 1) {
            throw new BizException("流程未发布，无法发起");
        }
        return definition;
    }

    public static List<WfNode> parseNodes(String nodeConfig) {
        WfNodeConfig config = JsonUtils.fromJson(nodeConfig, WfNodeConfig.class);
        if (config == null || config.getNodes() == null) {
            throw new BizException("流程节点配置为空");
        }
        return config.getNodes();
    }

    public static List<WfFormField> parseForm(String formConfig) {
        if (!StringUtils.hasText(formConfig) || "[]".equals(formConfig.trim())) {
            return List.of();
        }
        return JsonUtils.fromJson(formConfig, new TypeReference<List<WfFormField>>() {
        });
    }

    public static void validateNodes(String nodeConfig) {
        List<WfNode> nodes = parseNodes(nodeConfig);
        if (nodes.size() < 2) {
            throw new BizException("流程至少需要开始和结束节点");
        }
        if (!"start".equals(nodes.get(0).getType())) {
            throw new BizException("第一个节点必须是开始节点");
        }
        if (!"end".equals(nodes.get(nodes.size() - 1).getType())) {
            throw new BizException("最后一个节点必须是结束节点");
        }
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < nodes.size(); i++) {
            WfNode node = nodes.get(i);
            if (!StringUtils.hasText(node.getId()) || !StringUtils.hasText(node.getName())) {
                throw new BizException("节点编号和名称不能为空");
            }
            if (!ids.add(node.getId())) {
                throw new BizException("节点编号重复：" + node.getId());
            }
            String type = node.getType();
            if (i > 0 && i < nodes.size() - 1) {
                if ("approval".equals(type)) {
                    if (!"user".equals(node.getAssigneeType()) && !"role".equals(node.getAssigneeType())) {
                        throw new BizException("节点「" + node.getName() + "」审批人类型必须是用户或角色");
                    }
                    if (node.getAssigneeIds() == null || node.getAssigneeIds().isEmpty()) {
                        throw new BizException("节点「" + node.getName() + "」未选择审批人");
                    }
                    if (!"ALL".equals(node.getMode()) && !"OR".equals(node.getMode())) {
                        throw new BizException("节点「" + node.getName() + "」审批方式必须是会签(ALL)或或签(OR)");
                    }
                } else if ("cc".equals(type)) {
                    if (node.getAssigneeIds() == null || node.getAssigneeIds().isEmpty()) {
                        throw new BizException("抄送节点「" + node.getName() + "」未选择抄送人");
                    }
                } else {
                    throw new BizException("中间节点类型只能是审批或抄送");
                }
            }
            if (StringUtils.hasText(node.getCondition())) {
                try {
                    ConditionEvaluator.validate(node.getCondition());
                } catch (Exception e) {
                    throw new BizException("节点「" + node.getName() + "」条件表达式错误：" + e.getMessage());
                }
            }
        }
    }

    private void validateForm(String formConfig) {
        List<WfFormField> fields = parseForm(formConfig);
        Set<String> keys = new HashSet<>();
        for (WfFormField field : fields) {
            if (!StringUtils.hasText(field.getKey()) || !StringUtils.hasText(field.getLabel())) {
                throw new BizException("表单字段的键和名称不能为空");
            }
            if (!keys.add(field.getKey())) {
                throw new BizException("表单字段键重复：" + field.getKey());
            }
            if (!List.of("text", "textarea", "number", "date", "select").contains(field.getType())) {
                throw new BizException("表单字段「" + field.getLabel() + "」类型不支持");
            }
        }
    }
}